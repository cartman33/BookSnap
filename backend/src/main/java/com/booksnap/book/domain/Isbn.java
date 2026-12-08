package com.booksnap.book.domain;

/**
 * ISBN 문자열을 books 테이블의 기본 키로 쓸 수 있는 형태로 정리합니다.
 *
 * <p>카카오 도서 검색 API는 isbn 필드에 ISBN-10과 ISBN-13을 공백으로 이어서 줍니다.
 * (예: "8972218081 9788972218081", 24자) 이 값을 그대로 쓰면 books.isbn 컬럼 길이(20자)를 넘어
 * 서재 추가가 실패하므로, ISBN-13이 있으면 그것을, 없으면 첫 번째 값을 고릅니다.
 */
public final class Isbn {

  /** books.isbn 컬럼 길이 */
  private static final int MAX_LENGTH = 20;

  private Isbn() {}

  /**
   * 정리한 ISBN을 반환합니다.
   *
   * @throws IllegalArgumentException ISBN으로 쓸 수 있는 값이 없는 경우
   */
  public static String normalize(String raw) {
    String isbn = normalizeOrNull(raw);
    if (isbn == null) {
      throw new IllegalArgumentException("ISBN이 올바르지 않습니다.");
    }
    return isbn;
  }

  /**
   * 정리한 ISBN을 반환합니다. 쓸 수 있는 값이 없으면 null을 반환합니다.
   */
  public static String normalizeOrNull(String raw) {
    if (raw == null) {
      return null;
    }
    String first = null;
    for (String token : raw.trim().split("\\s+")) {
      String candidate = token.replace("-", "");
      if (candidate.isEmpty() || candidate.length() > MAX_LENGTH || !isAlphanumeric(candidate)) {
        continue;
      }
      if (candidate.length() == 13) {
        return candidate;
      }
      if (first == null) {
        first = candidate;
      }
    }
    return first;
  }

  private static boolean isAlphanumeric(String value) {
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      boolean ok = (c >= '0' && c <= '9') || (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z');
      if (!ok) {
        return false;
      }
    }
    return true;
  }
}
