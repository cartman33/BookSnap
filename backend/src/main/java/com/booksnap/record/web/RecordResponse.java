package com.booksnap.record.web;

import com.booksnap.book.domain.Book;
import java.time.Instant;

/**
 * 독서 기록 응답입니다.
 *
 * @param id            기록 ID
 * @param userBookId    기록이 속한 서재 도서 ID
 * @param pageNumber    페이지 번호 (없을 수 있음)
 * @param imageKey      사진의 저장소 키. 값이 바뀌지 않으므로 앱에서 이미지 캐시 키로 씁니다.
 * @param imageUrl      사진을 내려받을 수 있는 URL (일정 시간 뒤 만료, 사진이 없으면 null)
 * @param extractedText 추출한 문장
 * @param createdAt     기록 일시 (UTC, ISO-8601)
 * @param book          기록이 속한 책 정보 (캘린더·검색처럼 여러 책의 기록이 섞이는 화면에서 사용)
 */
public record RecordResponse(
    Long id,
    Long userBookId,
    Integer pageNumber,
    String imageKey,
    String imageUrl,
    String extractedText,
    Instant createdAt,
    BookSummary book) {

  public record BookSummary(String isbn, String title, String author, String thumbnailUrl) {

    public static BookSummary of(Book book) {
      return new BookSummary(book.getIsbn(), book.getTitle(), book.getAuthor(), book.getThumbnailUrl());
    }
  }
}
