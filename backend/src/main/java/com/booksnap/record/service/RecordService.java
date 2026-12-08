package com.booksnap.record.service;

import com.booksnap.book.domain.UserBook;
import com.booksnap.book.domain.UserBookRepository;
import com.booksnap.common.exception.ApiException;
import com.booksnap.common.jpa.LikePattern;
import com.booksnap.common.web.PageResponse;
import com.booksnap.record.domain.Record;
import com.booksnap.record.domain.RecordRepository;
import com.booksnap.record.web.CalendarMonthResponse;
import com.booksnap.record.web.CreateRecordRequest;
import com.booksnap.record.web.RecordResponse;
import com.booksnap.record.web.UpdateRecordRequest;
import com.booksnap.storage.ImageKeys;
import com.booksnap.storage.ImageStorage;
import com.booksnap.storage.ImagesOrphanedEvent;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 독서 기록(추출한 문장)의 저장·조회·수정·삭제를 담당하는 서비스입니다.
 */
@Service
public class RecordService {

  private static final int DEFAULT_PAGE_SIZE = 20;
  private static final int MAX_PAGE_SIZE = 50;
  private static final int MAX_QUERY_LENGTH = 100;

  private final RecordRepository recordRepository;
  private final UserBookRepository userBookRepository;
  private final ImageStorage imageStorage;
  private final ApplicationEventPublisher eventPublisher;
  private final ZoneId defaultZone;

  public RecordService(
      RecordRepository recordRepository,
      UserBookRepository userBookRepository,
      ImageStorage imageStorage,
      ApplicationEventPublisher eventPublisher,
      @Value("${booksnap.default-time-zone:Asia/Seoul}") String defaultTimeZone) {
    this.recordRepository = recordRepository;
    this.userBookRepository = userBookRepository;
    this.imageStorage = imageStorage;
    this.eventPublisher = eventPublisher;
    this.defaultZone = ZoneId.of(defaultTimeZone);
  }

  /**
   * 내 서재의 책에 기록을 남깁니다.
   */
  @Transactional
  public RecordResponse create(Long userId, CreateRecordRequest req) {
    UserBook userBook =
        userBookRepository
            .findOwned(req.userBookId(), userId)
            .orElseThrow(() -> ApiException.notFound("서재에서 책을 찾을 수 없습니다."));

    String imageKey = null;
    if (req.imageKey() != null && !req.imageKey().isBlank()) {
      imageKey = req.imageKey().trim();
      // 키에 들어 있는 사용자 ID로 "내가 올린 사진"인지 확인합니다. 남의 사진 키를 끼워 넣을 수 없습니다.
      if (!ImageKeys.isOwnedBy(imageKey, userId)) {
        throw ApiException.badRequest("사진 정보가 올바르지 않습니다.");
      }
    }

    Record record =
        recordRepository.save(new Record(userBook, req.pageNumber(), imageKey, req.extractedText().trim()));
    return toResponse(record);
  }

  /**
   * 기록 한 건을 조회합니다.
   */
  @Transactional(readOnly = true)
  public RecordResponse get(Long userId, Long recordId) {
    return toResponse(findOwned(userId, recordId));
  }

  /**
   * 피드를 최신순으로 조회합니다. userBookId가 있으면 그 책의 기록만, 없으면 내 모든 기록을 봅니다.
   */
  @Transactional(readOnly = true)
  public PageResponse<RecordResponse> feed(Long userId, Long userBookId, Integer page, Integer size) {
    Pageable pageable = pageable(page, size);
    Slice<Record> slice;
    if (userBookId == null) {
      slice = recordRepository.findFeedByUser(userId, pageable);
    } else {
      if (userBookRepository.findOwned(userBookId, userId).isEmpty()) {
        throw ApiException.notFound("서재에서 책을 찾을 수 없습니다.");
      }
      slice = recordRepository.findFeedByUserBook(userBookId, userId, pageable);
    }
    return PageResponse.from(slice, this::toResponse);
  }

  /**
   * 월간 조회: 해당 월에 기록을 남긴 날짜와 날짜별 기록 수를 반환합니다. (캘린더 마커용)
   */
  @Transactional(readOnly = true)
  public CalendarMonthResponse calendar(Long userId, int year, int month, String timeZone) {
    ZoneId zone = RecordCalendar.resolveZone(timeZone, defaultZone);
    RecordCalendar.Range range = RecordCalendar.monthRange(year, month, zone);

    List<CalendarMonthResponse.Day> days =
        RecordCalendar.countByDay(
                recordRepository.findCreatedAtByUserBetween(userId, range.from(), range.to()), zone)
            .entrySet()
            .stream()
            .map(entry -> new CalendarMonthResponse.Day(entry.getKey(), entry.getValue()))
            .toList();
    return new CalendarMonthResponse(year, month, zone.getId(), days);
  }

  /**
   * 일간 조회: 해당 날짜에 남긴 기록을 최신순으로 반환합니다.
   */
  @Transactional(readOnly = true)
  public List<RecordResponse> daily(Long userId, LocalDate date, String timeZone) {
    ZoneId zone = RecordCalendar.resolveZone(timeZone, defaultZone);
    RecordCalendar.Range range = RecordCalendar.dayRange(date, zone);
    return recordRepository.findByUserBetween(userId, range.from(), range.to()).stream()
        .map(this::toResponse)
        .toList();
  }

  /**
   * 문장 검색: 추출한 문장에 검색어가 들어 있는 기록을 최신순으로 반환합니다.
   */
  @Transactional(readOnly = true)
  public PageResponse<RecordResponse> search(Long userId, String query, Integer page, Integer size) {
    String keyword = query == null ? "" : query.trim();
    if (keyword.isEmpty()) {
      throw ApiException.badRequest("검색어를 입력해 주세요.");
    }
    if (keyword.length() > MAX_QUERY_LENGTH) {
      throw ApiException.badRequest("검색어가 너무 깁니다.");
    }
    Slice<Record> slice =
        recordRepository.search(userId, LikePattern.contains(keyword), pageable(page, size));
    return PageResponse.from(slice, this::toResponse);
  }

  /**
   * 기록의 페이지 번호와 문장을 수정합니다.
   */
  @Transactional
  public RecordResponse update(Long userId, Long recordId, UpdateRecordRequest req) {
    Record record = findOwned(userId, recordId);
    record.update(req.pageNumber(), req.extractedText().trim());
    return toResponse(record);
  }

  /**
   * 기록을 삭제합니다. 사진 파일은 트랜잭션이 커밋된 뒤 저장소에서 지워집니다.
   */
  @Transactional
  public void delete(Long userId, Long recordId) {
    Record record = findOwned(userId, recordId);
    String imageKey = record.getImageKey();
    recordRepository.delete(record);
    // 같은 사진을 쓰는 다른 기록이 남아 있으면 파일은 지우지 않습니다.
    if (imageKey != null && !recordRepository.existsByImageKey(imageKey)) {
      eventPublisher.publishEvent(new ImagesOrphanedEvent(List.of(imageKey)));
    }
  }

  private Record findOwned(Long userId, Long recordId) {
    // 남의 기록은 "없는 기록"과 똑같이 404로 응답해 존재 여부를 드러내지 않습니다.
    return recordRepository
        .findOwned(recordId, userId)
        .orElseThrow(() -> ApiException.notFound("기록을 찾을 수 없습니다."));
  }

  private static Pageable pageable(Integer page, Integer size) {
    int pageNumber = (page == null || page < 0) ? 0 : page;
    int pageSize = (size == null || size < 1) ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
    return PageRequest.of(pageNumber, pageSize);
  }

  private RecordResponse toResponse(Record record) {
    UserBook userBook = record.getUserBook();
    String imageKey = record.getImageKey();
    return new RecordResponse(
        record.getId(),
        userBook.getId(),
        record.getPageNumber(),
        imageKey,
        imageKey == null ? null : imageStorage.accessUrl(imageKey),
        record.getExtractedText(),
        record.getCreatedAt(),
        RecordResponse.BookSummary.of(userBook.getBook()));
  }
}
