package com.booksnap.record.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RecordCalendarTest {

  private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

  @Test
  @DisplayName("월 구간은 사용자 시간대의 1일 0시부터 다음 달 1일 0시 전까지다")
  void monthRangeFollowsUserTimeZone() {
    RecordCalendar.Range range = RecordCalendar.monthRange(2026, 12, SEOUL);

    // 서울은 UTC+9 → 12월 1일 0시 = UTC 11월 30일 15시
    assertEquals(Instant.parse("2026-11-30T15:00:00Z"), range.from());
    assertEquals(Instant.parse("2026-12-31T15:00:00Z"), range.to());

    RecordCalendar.Range utc = RecordCalendar.monthRange(2028, 2, ZoneOffset.UTC);
    assertEquals(Duration.ofDays(29), Duration.between(utc.from(), utc.to()), "2028년 2월은 윤달");
  }

  @Test
  @DisplayName("일 구간은 그 날짜의 0시부터 다음 날 0시 전까지다")
  void dayRangeFollowsUserTimeZone() {
    RecordCalendar.Range range = RecordCalendar.dayRange(LocalDate.of(2026, 12, 8), SEOUL);

    assertEquals(Instant.parse("2026-12-07T15:00:00Z"), range.from());
    assertEquals(Instant.parse("2026-12-08T15:00:00Z"), range.to());
  }

  @Test
  @DisplayName("서머타임이 시작되는 날은 하루가 23시간이다")
  void dayRangeHandlesDaylightSaving() {
    ZoneId newYork = ZoneId.of("America/New_York");

    RecordCalendar.Range range = RecordCalendar.dayRange(LocalDate.of(2026, 3, 8), newYork);

    assertEquals(Duration.ofHours(23), Duration.between(range.from(), range.to()));
  }

  @Test
  @DisplayName("같은 시각이라도 시간대에 따라 다른 날짜로 집계된다")
  void countsByLocalDate() {
    List<Instant> createdAts =
        List.of(
            Instant.parse("2026-12-07T14:59:59Z"), // 서울 12/7 23:59
            Instant.parse("2026-12-07T15:00:00Z"), // 서울 12/8 00:00
            Instant.parse("2026-12-08T03:00:00Z"), // 서울 12/8 12:00
            Instant.parse("2026-12-09T23:00:00Z")); // 서울 12/10 08:00

    Map<LocalDate, Long> seoul = RecordCalendar.countByDay(createdAts, SEOUL);
    assertEquals(
        Map.of(LocalDate.of(2026, 12, 7), 1L, LocalDate.of(2026, 12, 8), 2L, LocalDate.of(2026, 12, 10), 1L),
        seoul);
    assertEquals(
        List.of(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 10)),
        List.copyOf(seoul.keySet()),
        "날짜 오름차순");

    Map<LocalDate, Long> utc = RecordCalendar.countByDay(createdAts, ZoneOffset.UTC);
    assertEquals(
        Map.of(LocalDate.of(2026, 12, 7), 2L, LocalDate.of(2026, 12, 8), 1L, LocalDate.of(2026, 12, 9), 1L), utc);
  }

  @Test
  @DisplayName("시간대가 비어 있으면 기본 시간대를 쓰고, 모르는 시간대는 거부한다")
  void resolvesTimeZone() {
    assertEquals(SEOUL, RecordCalendar.resolveZone(null, SEOUL));
    assertEquals(SEOUL, RecordCalendar.resolveZone("  ", SEOUL));
    assertEquals(ZoneId.of("Europe/Paris"), RecordCalendar.resolveZone(" Europe/Paris ", SEOUL));
    assertThrows(IllegalArgumentException.class, () -> RecordCalendar.resolveZone("Mars/Olympus", SEOUL));
  }

  @Test
  @DisplayName("범위를 벗어난 연·월·일은 거부한다")
  void rejectsOutOfRangeDates() {
    assertThrows(IllegalArgumentException.class, () -> RecordCalendar.monthRange(2026, 13, SEOUL));
    assertThrows(IllegalArgumentException.class, () -> RecordCalendar.monthRange(2026, 0, SEOUL));
    assertThrows(IllegalArgumentException.class, () -> RecordCalendar.monthRange(1999, 12, SEOUL));
    assertThrows(IllegalArgumentException.class, () -> RecordCalendar.dayRange(LocalDate.of(9999, 1, 1), SEOUL));
    assertThrows(IllegalArgumentException.class, () -> RecordCalendar.dayRange(null, SEOUL));
  }
}
