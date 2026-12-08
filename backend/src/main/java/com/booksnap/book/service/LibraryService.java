package com.booksnap.book.service;

import com.booksnap.book.domain.Book;
import com.booksnap.book.domain.BookRepository;
import com.booksnap.book.domain.BookStatus;
import com.booksnap.book.domain.Isbn;
import com.booksnap.book.domain.UserBook;
import com.booksnap.book.domain.UserBookRepository;
import com.booksnap.book.web.AddBookRequest;
import com.booksnap.book.web.MyBookResponse;
import com.booksnap.common.exception.ApiException;
import com.booksnap.record.domain.RecordRepository;
import com.booksnap.record.domain.RecordStats;
import com.booksnap.storage.ImagesOrphanedEvent;
import com.booksnap.user.domain.User;
import com.booksnap.user.domain.UserRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 내 서재(등록 · 조회 · 상태 변경 · 삭제)를 담당하는 서비스 클래스입니다.
 */
@Service
public class LibraryService {

  private final UserRepository userRepository;
  private final BookRepository bookRepository;
  private final UserBookRepository userBookRepository;
  private final RecordRepository recordRepository;
  private final ApplicationEventPublisher eventPublisher;

  public LibraryService(
      UserRepository userRepository,
      BookRepository bookRepository,
      UserBookRepository userBookRepository,
      RecordRepository recordRepository,
      ApplicationEventPublisher eventPublisher) {
    this.userRepository = userRepository;
    this.bookRepository = bookRepository;
    this.userBookRepository = userBookRepository;
    this.recordRepository = recordRepository;
    this.eventPublisher = eventPublisher;
  }

  /**
   * 검색된 도서를 내 서재에 등록합니다.
   */
  @Transactional
  public MyBookResponse add(Long userId, AddBookRequest req) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> ApiException.unauthorized("사용자를 찾을 수 없습니다."));

    // 1. 도서 메타데이터가 없으면 새로 저장
    String isbn = Isbn.normalize(req.isbn());
    Book book =
        bookRepository
            .findById(isbn)
            .orElseGet(
                () ->
                    bookRepository.save(
                        new Book(
                            isbn,
                            clip(req.title(), 255),
                            clip(req.author(), 255),
                            clipUrl(req.thumbnailUrl(), 500),
                            clip(req.publisher(), 100))));

    // 2. 이미 서재에 등록되어 있는지 확인
    if (userBookRepository.existsByUserIdAndBookIsbn(userId, isbn)) {
      throw new IllegalArgumentException("이미 서재에 등록된 도서입니다.");
    }

    // 3. 서재에 추가
    UserBook userBook = userBookRepository.save(new UserBook(user, book, BookStatus.READING));
    return MyBookResponse.of(userBook, null);
  }

  /**
   * 내 서재 목록을 조회합니다. 최근에 기록을 남겼거나 최근에 추가한 책이 앞에 옵니다.
   */
  @Transactional(readOnly = true)
  public List<MyBookResponse> list(Long userId) {
    Map<Long, RecordStats> statsByUserBook =
        recordRepository.summarizeByUser(userId).stream()
            .collect(Collectors.toMap(RecordStats::userBookId, Function.identity()));

    return userBookRepository.findAllWithBookByUserId(userId).stream()
        .map(userBook -> MyBookResponse.of(userBook, statsByUserBook.get(userBook.getId())))
        .sorted(Comparator.comparing(MyBookResponse::lastActivityAt).reversed())
        .toList();
  }

  /**
   * 내 서재의 도서 한 권을 조회합니다.
   */
  @Transactional(readOnly = true)
  public MyBookResponse get(Long userId, Long userBookId) {
    return toResponse(findOwned(userId, userBookId));
  }

  /**
   * 읽기 상태(읽는 중/완독)를 변경합니다.
   */
  @Transactional
  public MyBookResponse updateStatus(Long userId, Long userBookId, BookStatus status) {
    UserBook userBook = findOwned(userId, userBookId);
    userBook.updateStatus(status);
    return toResponse(userBook);
  }

  /**
   * 서재에서 도서를 삭제합니다. 그 책에 남긴 기록도 함께 지워지고,
   * 기록에 딸린 사진 파일은 트랜잭션이 커밋된 뒤 저장소에서 지워집니다.
   * (books 테이블의 도서 메타데이터는 다른 사용자와 공유하므로 남겨 둡니다.)
   */
  @Transactional
  public void remove(Long userId, Long userBookId) {
    UserBook userBook = findOwned(userId, userBookId);

    List<String> imageKeys = recordRepository.findImageKeysByUserBook(userBookId);
    recordRepository.deleteAllByUserBook(userBookId);
    userBookRepository.delete(userBook);

    // 같은 사진을 쓰는 다른 기록이 남아 있으면 파일은 지우지 않습니다.
    List<String> orphaned =
        imageKeys.stream().distinct().filter(key -> !recordRepository.existsByImageKey(key)).toList();
    if (!orphaned.isEmpty()) {
      eventPublisher.publishEvent(new ImagesOrphanedEvent(orphaned));
    }
  }

  private UserBook findOwned(Long userId, Long userBookId) {
    // 남의 서재 도서는 "없는 도서"와 똑같이 404로 응답해 존재 여부를 드러내지 않습니다.
    return userBookRepository
        .findOwned(userBookId, userId)
        .orElseThrow(() -> ApiException.notFound("서재에서 책을 찾을 수 없습니다."));
  }

  private MyBookResponse toResponse(UserBook userBook) {
    RecordStats stats = recordRepository.summarizeByUserBook(userBook.getId()).orElse(null);
    return MyBookResponse.of(userBook, stats);
  }

  /**
   * 앞뒤 공백을 떼고 books 테이블의 컬럼 길이에 맞춰 자릅니다. 비어 있으면 null을 반환합니다.
   */
  private static String clip(String value, int maxLength) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
  }

  /**
   * 주소는 중간에서 자르면 열리지 않으므로, 컬럼 길이를 넘으면 저장하지 않습니다.
   */
  private static String clipUrl(String url, int maxLength) {
    if (url == null || url.isBlank() || url.trim().length() > maxLength) {
      return null;
    }
    return url.trim();
  }
}
