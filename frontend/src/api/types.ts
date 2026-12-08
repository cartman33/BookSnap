/**
 * 백엔드 API의 요청/응답 타입입니다. 필드 이름은 서버의 DTO와 일치해야 합니다.
 */

export type Tokens = {
  accessToken: string;
  refreshToken: string;
};

export type Me = {
  id: number;
  email: string;
  nickname: string;
  createdAt: string;
  stats: {
    bookCount: number;
    completedCount: number;
    recordCount: number;
  };
};

export type BookStatus = "READING" | "COMPLETED";

/** 도서 검색 결과 (GET /api/books/search) */
export type BookSearchResult = {
  isbn: string;
  title: string;
  author: string;
  thumbnailUrl: string | null;
  publisher: string | null;
};

/** 내 서재의 도서 (GET /api/books/library) */
export type MyBook = {
  userBookId: number;
  isbn: string;
  title: string;
  author: string | null;
  thumbnailUrl: string | null;
  publisher: string | null;
  status: BookStatus;
  /** 서재에 추가한 일시 (ISO-8601, UTC) */
  addedAt: string;
  recordCount: number;
  lastRecordAt: string | null;
};

/** 사진 위 글자 영역. 모든 값은 사진 크기에 대한 비율(0~1)입니다. */
export type BoundingBox = {
  x: number;
  y: number;
  width: number;
  height: number;
};

/** OCR로 인식한 단어 하나 */
export type OcrWord = {
  text: string;
  box: BoundingBox;
  /** 이 단어 뒤에 이어 붙일 문자열: ""(바로 붙임), " "(띄어쓰기), "\n"(문단 끝) */
  separator: string;
  /** 단어가 속한 문단 번호 */
  paragraph: number;
};

/** 사진 업로드 + OCR 결과 (POST /api/scans) */
export type ScanResult = {
  imageKey: string;
  imageUrl: string;
  width: number;
  height: number;
  text: string;
  words: OcrWord[];
};

export type BookSummary = {
  isbn: string;
  title: string;
  author: string | null;
  thumbnailUrl: string | null;
};

/** 독서 기록 */
export type RecordItem = {
  id: number;
  userBookId: number;
  pageNumber: number | null;
  /** 저장소 키. 값이 바뀌지 않아 이미지 캐시 키로 씁니다. */
  imageKey: string | null;
  /** 일정 시간 뒤 만료되는 이미지 주소 */
  imageUrl: string | null;
  extractedText: string;
  /** 기록 일시 (ISO-8601, UTC) */
  createdAt: string;
  book: BookSummary;
};

/** 무한 스크롤용 목록 응답 */
export type Page<T> = {
  items: T[];
  page: number;
  size: number;
  hasNext: boolean;
};

/** 월간 캘린더 (GET /api/records/calendar) */
export type CalendarMonth = {
  year: number;
  month: number;
  timeZone: string;
  days: { date: string; count: number }[];
};
