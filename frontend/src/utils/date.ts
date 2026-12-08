/**
 * 날짜 표시와 계산에 쓰는 작은 함수들입니다.
 * 서버는 기록 일시를 UTC(ISO-8601)로 주고, 화면에는 기기의 현지 시각으로 보여줍니다.
 */

const pad2 = (value: number) => String(value).padStart(2, "0");

/** 기기의 시간대 이름 (예: Asia/Seoul). 알 수 없으면 한국 시간으로 봅니다. */
export function deviceTimeZone(): string {
  try {
    const zone = Intl.DateTimeFormat().resolvedOptions().timeZone;
    if (zone && zone.includes("/")) return zone;
    if (zone === "UTC") return zone;
  } catch {
    // Intl을 쓸 수 없는 환경
  }
  return "Asia/Seoul";
}

/** Date를 현지 날짜 기준 "yyyy-MM-dd"로 바꿉니다. (캘린더 날짜 키, 일간 조회 파라미터) */
export function toDateKey(date: Date): string {
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`;
}

/** 오늘 날짜의 "yyyy-MM-dd" */
export function todayKey(): string {
  return toDateKey(new Date());
}

/** "yyyy-MM-dd" → { year, month(1~12), day } */
export function parseDateKey(key: string): { year: number; month: number; day: number } {
  const [year, month, day] = key.split("-").map(Number);
  return { year, month, day };
}

/** ISO 일시 → "2026.12.08" */
export function formatDate(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return "";
  return `${date.getFullYear()}.${pad2(date.getMonth() + 1)}.${pad2(date.getDate())}`;
}

/** ISO 일시 → "2026.12.08 21:05" */
export function formatDateTime(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return "";
  return `${formatDate(iso)} ${pad2(date.getHours())}:${pad2(date.getMinutes())}`;
}

const WEEKDAYS = ["일", "월", "화", "수", "목", "금", "토"];

/** "yyyy-MM-dd" → "12월 8일 (화)" */
export function formatDayLabel(key: string): string {
  const { year, month, day } = parseDateKey(key);
  const weekday = WEEKDAYS[new Date(year, month - 1, day).getDay()];
  return `${month}월 ${day}일 (${weekday})`;
}
