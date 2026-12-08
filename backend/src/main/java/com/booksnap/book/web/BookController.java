package com.booksnap.book.web;

import com.booksnap.book.service.BookSearchService;
import com.booksnap.book.service.LibraryService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 도서 검색 및 내 서재 관련 API를 제공하는 컨트롤러입니다.
 */
@RestController
@RequestMapping("/api/books")
public class BookController {

  private final BookSearchService bookSearchService;
  private final LibraryService libraryService;

  public BookController(BookSearchService bookSearchService, LibraryService libraryService) {
    this.bookSearchService = bookSearchService;
    this.libraryService = libraryService;
  }

  /**
   * 카카오 API를 통해 도서를 검색합니다. (프록시)
   */
  @GetMapping("/search")
  public ResponseEntity<List<BookSearchResponse>> search(@RequestParam("query") String query) {
    return ResponseEntity.ok(bookSearchService.search(query));
  }

  /**
   * 검색된 도서를 사용자의 서재에 추가합니다.
   */
  @PostMapping("/library")
  public ResponseEntity<MyBookResponse> addToLibrary(
      @AuthenticationPrincipal Long userId, @Valid @RequestBody AddBookRequest req) {
    return ResponseEntity.ok(libraryService.add(userId, req));
  }

  /**
   * 내 서재 목록을 조회합니다.
   */
  @GetMapping("/library")
  public ResponseEntity<List<MyBookResponse>> getMyLibrary(@AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(libraryService.list(userId));
  }

  /**
   * 내 서재의 도서 한 권을 조회합니다. (도서별 피드 화면의 머리말)
   */
  @GetMapping("/library/{userBookId}")
  public ResponseEntity<MyBookResponse> getMyBook(
      @AuthenticationPrincipal Long userId, @PathVariable("userBookId") Long userBookId) {
    return ResponseEntity.ok(libraryService.get(userId, userBookId));
  }

  /**
   * 읽기 상태(읽는 중/완독)를 변경합니다.
   */
  @PatchMapping("/library/{userBookId}")
  public ResponseEntity<MyBookResponse> updateStatus(
      @AuthenticationPrincipal Long userId,
      @PathVariable("userBookId") Long userBookId,
      @Valid @RequestBody UpdateBookStatusRequest req) {
    return ResponseEntity.ok(libraryService.updateStatus(userId, userBookId, req.status()));
  }

  /**
   * 서재에서 도서를 삭제합니다. 그 책에 남긴 기록도 함께 삭제됩니다.
   */
  @DeleteMapping("/library/{userBookId}")
  public ResponseEntity<Void> removeFromLibrary(
      @AuthenticationPrincipal Long userId, @PathVariable("userBookId") Long userBookId) {
    libraryService.remove(userId, userBookId);
    return ResponseEntity.noContent().build();
  }
}
