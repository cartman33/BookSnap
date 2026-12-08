import { api } from "./client";
import type { CalendarMonth, Page, RecordItem } from "./types";

export type CreateRecordInput = {
  userBookId: number;
  pageNumber: number | null;
  imageKey: string | null;
  extractedText: string;
};

export async function createRecord(input: CreateRecordInput): Promise<RecordItem> {
  const { data } = await api.post<RecordItem>("/api/records", input);
  return data;
}

/** 도서별 피드 (최신순). page는 0부터 시작합니다. */
export async function fetchBookFeed(userBookId: number, page = 0, size = 20): Promise<Page<RecordItem>> {
  const { data } = await api.get<Page<RecordItem>>("/api/records", { params: { userBookId, page, size } });
  return data;
}

/** 해당 월에 기록을 남긴 날짜들 (캘린더 마커). month는 1~12입니다. */
export async function fetchCalendarMonth(year: number, month: number, timeZone: string): Promise<CalendarMonth> {
  const { data } = await api.get<CalendarMonth>("/api/records/calendar", {
    params: { year, month, tz: timeZone },
  });
  return data;
}

/** 해당 날짜(yyyy-MM-dd)에 남긴 기록 */
export async function fetchDailyRecords(date: string, timeZone: string): Promise<RecordItem[]> {
  const { data } = await api.get<RecordItem[]>("/api/records/daily", { params: { date, tz: timeZone } });
  return data;
}

/** 문장 검색 */
export async function searchRecords(query: string, page = 0, size = 20): Promise<Page<RecordItem>> {
  const { data } = await api.get<Page<RecordItem>>("/api/records/search", { params: { q: query, page, size } });
  return data;
}

export async function updateRecord(
  id: number,
  input: { pageNumber: number | null; extractedText: string },
): Promise<RecordItem> {
  const { data } = await api.put<RecordItem>(`/api/records/${id}`, input);
  return data;
}

export async function deleteRecord(id: number): Promise<void> {
  await api.delete(`/api/records/${id}`);
}
