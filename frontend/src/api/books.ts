import { api } from "./client";
import type { BookSearchResult, BookStatus, MyBook } from "./types";

/** 카카오 도서 검색 (백엔드 프록시) */
export async function searchBooks(query: string): Promise<BookSearchResult[]> {
  // 검색어는 params로 넘겨야 한글·공백·&가 올바르게 인코딩됩니다.
  const { data } = await api.get<BookSearchResult[]>("/api/books/search", { params: { query } });
  return data;
}

export async function addToLibrary(book: BookSearchResult): Promise<MyBook> {
  const { data } = await api.post<MyBook>("/api/books/library", book);
  return data;
}

export async function fetchLibrary(): Promise<MyBook[]> {
  const { data } = await api.get<MyBook[]>("/api/books/library");
  return data;
}

export async function fetchMyBook(userBookId: number): Promise<MyBook> {
  const { data } = await api.get<MyBook>(`/api/books/library/${userBookId}`);
  return data;
}

export async function updateBookStatus(userBookId: number, status: BookStatus): Promise<MyBook> {
  const { data } = await api.patch<MyBook>(`/api/books/library/${userBookId}`, { status });
  return data;
}

/** 서재에서 책을 지웁니다. 그 책에 남긴 기록도 함께 지워집니다. */
export async function removeFromLibrary(userBookId: number): Promise<void> {
  await api.delete(`/api/books/library/${userBookId}`);
}
