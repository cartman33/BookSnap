package com.booksnap.book.web;

import com.booksnap.book.domain.Book;
import com.booksnap.book.domain.UserBook;
import com.booksnap.record.domain.RecordStats;
import java.time.Instant;

/**
 * 내 서재의 도서 한 권입니다.
 *
 * @param userBookId   서재 도서 ID
 * @param status       읽기 상태 (READING, COMPLETED)
 * @param addedAt      서재에 추가한 일시
 * @param recordCount  이 책에 남긴 기록 수
 * @param lastRecordAt 가장 최근에 기록을 남긴 일시 (기록이 없으면 null)
 */
public record MyBookResponse(
    Long userBookId,
    String isbn,
    String title,
    String author,
    String thumbnailUrl,
    String publisher,
    String status,
    Instant addedAt,
    long recordCount,
    Instant lastRecordAt) {

  /**
   * @param stats 이 책의 기록 요약. 기록이 하나도 없으면 null
   */
  public static MyBookResponse of(UserBook userBook, RecordStats stats) {
    Book book = userBook.getBook();
    return new MyBookResponse(
        userBook.getId(),
        book.getIsbn(),
        book.getTitle(),
        book.getAuthor(),
        book.getThumbnailUrl(),
        book.getPublisher(),
        userBook.getStatus().name(),
        userBook.getAddedAt(),
        stats == null ? 0 : stats.recordCount(),
        stats == null ? null : stats.lastRecordAt());
  }

  /**
   * 서재 정렬 기준: 마지막으로 기록을 남긴 시각, 기록이 없으면 서재에 추가한 시각
   */
  public Instant lastActivityAt() {
    return (lastRecordAt != null && lastRecordAt.isAfter(addedAt)) ? lastRecordAt : addedAt;
  }
}
