package com.booksnap.record.web;

import com.booksnap.common.web.PageResponse;
import com.booksnap.record.service.RecordService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 독서 기록 CRUD와 피드·캘린더·검색 조회 API를 제공하는 컨트롤러입니다.
 */
@RestController
@RequestMapping("/api/records")
public class RecordController {

  private final RecordService recordService;

  public RecordController(RecordService recordService) {
    this.recordService = recordService;
  }

  /**
   * 기록을 저장합니다.
   */
  @PostMapping
  public ResponseEntity<RecordResponse> create(
      @AuthenticationPrincipal Long userId, @Valid @RequestBody CreateRecordRequest req) {
    return ResponseEntity.status(HttpStatus.CREATED).body(recordService.create(userId, req));
  }

  /**
   * 피드를 최신순으로 조회합니다. userBookId를 주면 그 책의 기록만 조회합니다. (도서별 피드)
   */
  @GetMapping
  public ResponseEntity<PageResponse<RecordResponse>> feed(
      @AuthenticationPrincipal Long userId,
      @RequestParam(name = "userBookId", required = false) Long userBookId,
      @RequestParam(name = "page", required = false) Integer page,
      @RequestParam(name = "size", required = false) Integer size) {
    return ResponseEntity.ok(recordService.feed(userId, userBookId, page, size));
  }

  /**
   * 월간 조회: 해당 월에 기록을 남긴 날짜 목록을 조회합니다. (캘린더 마커)
   * tz에는 Asia/Seoul 같은 시간대 이름을 줍니다. 생략하면 서버 기본 시간대를 씁니다.
   */
  @GetMapping("/calendar")
  public ResponseEntity<CalendarMonthResponse> calendar(
      @AuthenticationPrincipal Long userId,
      @RequestParam("year") int year,
      @RequestParam("month") int month,
      @RequestParam(name = "tz", required = false) String timeZone) {
    return ResponseEntity.ok(recordService.calendar(userId, year, month, timeZone));
  }

  /**
   * 일간 조회: 해당 날짜(yyyy-MM-dd)에 남긴 기록을 조회합니다.
   */
  @GetMapping("/daily")
  public ResponseEntity<List<RecordResponse>> daily(
      @AuthenticationPrincipal Long userId,
      @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
      @RequestParam(name = "tz", required = false) String timeZone) {
    return ResponseEntity.ok(recordService.daily(userId, date, timeZone));
  }

  /**
   * 문장 검색: 추출한 문장에 검색어가 들어 있는 기록을 조회합니다.
   */
  @GetMapping("/search")
  public ResponseEntity<PageResponse<RecordResponse>> search(
      @AuthenticationPrincipal Long userId,
      @RequestParam("q") String query,
      @RequestParam(name = "page", required = false) Integer page,
      @RequestParam(name = "size", required = false) Integer size) {
    return ResponseEntity.ok(recordService.search(userId, query, page, size));
  }

  /**
   * 기록 한 건을 조회합니다.
   */
  @GetMapping("/{recordId}")
  public ResponseEntity<RecordResponse> get(
      @AuthenticationPrincipal Long userId, @PathVariable("recordId") Long recordId) {
    return ResponseEntity.ok(recordService.get(userId, recordId));
  }

  /**
   * 기록의 페이지 번호와 문장을 수정합니다.
   */
  @PutMapping("/{recordId}")
  public ResponseEntity<RecordResponse> update(
      @AuthenticationPrincipal Long userId,
      @PathVariable("recordId") Long recordId,
      @Valid @RequestBody UpdateRecordRequest req) {
    return ResponseEntity.ok(recordService.update(userId, recordId, req));
  }

  /**
   * 기록을 삭제합니다.
   */
  @DeleteMapping("/{recordId}")
  public ResponseEntity<Void> delete(
      @AuthenticationPrincipal Long userId, @PathVariable("recordId") Long recordId) {
    recordService.delete(userId, recordId);
    return ResponseEntity.noContent().build();
  }
}
