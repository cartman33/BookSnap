import { deviceTimeZone, formatDate, formatDateTime, formatDayLabel, parseDateKey, toDateKey } from "./date";

describe("date utils", () => {
  it("Date를 현지 날짜 기준 yyyy-MM-dd로 바꾼다", () => {
    expect(toDateKey(new Date(2026, 11, 8, 23, 59))).toBe("2026-12-08");
    expect(toDateKey(new Date(2026, 0, 1, 0, 0))).toBe("2026-01-01");
  });

  it("yyyy-MM-dd를 연·월·일로 나눈다", () => {
    expect(parseDateKey("2026-03-09")).toEqual({ year: 2026, month: 3, day: 9 });
  });

  it("서버가 준 ISO 일시를 현지 시각으로 표시한다", () => {
    // 현지 시각으로 만든 Date를 ISO(UTC)로 바꿨다가 다시 표시하면 처음의 현지 시각이 나와야 한다
    const iso = new Date(2026, 11, 8, 21, 5, 30).toISOString();
    expect(formatDate(iso)).toBe("2026.12.08");
    expect(formatDateTime(iso)).toBe("2026.12.08 21:05");
  });

  it("해석할 수 없는 값은 빈 문자열로 표시한다", () => {
    expect(formatDate("not-a-date")).toBe("");
    expect(formatDateTime("")).toBe("");
  });

  it("날짜 키를 요일이 붙은 문구로 바꾼다", () => {
    expect(formatDayLabel("2026-12-08")).toBe("12월 8일 (화)");
    expect(formatDayLabel("2026-03-01")).toBe("3월 1일 (일)");
  });

  it("기기 시간대 이름을 돌려준다", () => {
    const zone = deviceTimeZone();
    expect(zone === "UTC" || zone.includes("/")).toBe(true);
  });
});
