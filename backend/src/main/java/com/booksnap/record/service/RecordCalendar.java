package com.booksnap.record.service;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 캘린더 조회에 필요한 날짜 계산을 모아 둔 클래스입니다.
 *
 * <p>기록의 생성 일시는 UTC 기준 시각(Instant)으로 저장됩니다. "12월 8일의 기록"은 사용자가 있는 곳의
 * 12월 8일 0시부터 다음 날 0시 전까지를 뜻하므로, 사용자의 시간대로 구간을 계산한 뒤 Instant로 바꿔 조회합니다.
 * (예: 서울의 12월 8일 = UTC 12월 7일 15:00 ~ 12월 8일 15:00)
 */
public final class RecordCalendar {

  private static final int MIN_YEAR = 2000;
  private static final int MAX_YEAR = 2100;

  private RecordCalendar() {}

  /** 시작 시각은 포함하고 끝 시각은 포함하지 않는 구간 [from, to) */
  public record Range(Instant from, Instant to) {}

  /**
   * 시간대 이름(예: Asia/Seoul)을 ZoneId로 바꿉니다. 비어 있으면 기본 시간대를 씁니다.
   *
   * @throws IllegalArgumentException 알 수 없는 시간대인 경우
   */
  public static ZoneId resolveZone(String timeZone, ZoneId defaultZone) {
    if (timeZone == null || timeZone.isBlank()) {
      return defaultZone;
    }
    try {
      return ZoneId.of(timeZone.trim());
    } catch (DateTimeException e) {
      throw new IllegalArgumentException("알 수 없는 시간대입니다: " + timeZone);
    }
  }

  /**
   * 해당 월의 1일 0시부터 다음 달 1일 0시 전까지의 구간을 구합니다.
   *
   * @throws IllegalArgumentException 연도나 월이 범위를 벗어난 경우
   */
  public static Range monthRange(int year, int month, ZoneId zone) {
    if (year < MIN_YEAR || year > MAX_YEAR || month < 1 || month > 12) {
      throw new IllegalArgumentException("연도와 월이 올바르지 않습니다.");
    }
    YearMonth yearMonth = YearMonth.of(year, month);
    Instant from = yearMonth.atDay(1).atStartOfDay(zone).toInstant();
    Instant to = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant();
    return new Range(from, to);
  }

  /**
   * 해당 날짜의 0시부터 다음 날 0시 전까지의 구간을 구합니다.
   *
   * @throws IllegalArgumentException 날짜가 범위를 벗어난 경우
   */
  public static Range dayRange(LocalDate date, ZoneId zone) {
    if (date == null || date.getYear() < MIN_YEAR || date.getYear() > MAX_YEAR) {
      throw new IllegalArgumentException("날짜가 올바르지 않습니다.");
    }
    Instant from = date.atStartOfDay(zone).toInstant();
    Instant to = date.plusDays(1).atStartOfDay(zone).toInstant();
    return new Range(from, to);
  }

  /**
   * 생성 일시 목록을 사용자 시간대의 날짜별 개수로 집계합니다. 결과는 날짜 오름차순입니다.
   */
  public static Map<LocalDate, Long> countByDay(List<Instant> createdAts, ZoneId zone) {
    Map<LocalDate, Long> counts = new TreeMap<>();
    for (Instant createdAt : createdAts) {
      counts.merge(createdAt.atZone(zone).toLocalDate(), 1L, Long::sum);
    }
    return counts;
  }
}
