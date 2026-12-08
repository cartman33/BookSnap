package com.booksnap.user.web;

import java.time.Instant;

/**
 * 마이페이지 응답입니다. 내 정보와 독서 통계를 함께 담습니다.
 */
public record MeResponse(Long id, String email, String nickname, Instant createdAt, Stats stats) {

  /**
   * @param bookCount      서재에 담은 책 수
   * @param completedCount 그중 완독한 책 수
   * @param recordCount    지금까지 모은 문장(기록) 수
   */
  public record Stats(long bookCount, long completedCount, long recordCount) {}
}
