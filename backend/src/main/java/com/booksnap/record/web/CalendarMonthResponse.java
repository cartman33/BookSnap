package com.booksnap.record.web;

import java.time.LocalDate;
import java.util.List;

/**
 * 월간 캘린더 응답입니다. 기록을 남긴 날짜만 담깁니다.
 *
 * @param year     연도
 * @param month    월 (1~12)
 * @param timeZone 날짜를 나눌 때 기준으로 삼은 시간대
 * @param days     기록이 있는 날짜와 그날의 기록 수 (날짜 오름차순)
 */
public record CalendarMonthResponse(int year, int month, String timeZone, List<Day> days) {

  public record Day(LocalDate date, long count) {}
}
