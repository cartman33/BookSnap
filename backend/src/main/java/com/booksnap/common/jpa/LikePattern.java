package com.booksnap.common.jpa;

/**
 * JPQL LIKE 검색에 넣을 패턴을 만듭니다.
 *
 * <p>사용자가 입력한 검색어에 {@code %} 나 {@code _} 가 들어 있으면 와일드카드로 해석되어
 * 엉뚱한 결과가 나오므로, 이스케이프 문자({@code !})를 앞에 붙여 글자 그대로 찾게 합니다.
 * 쿼리에서는 {@code like :pattern escape '!'} 형태로 사용합니다.
 */
public final class LikePattern {

  /** 쿼리의 escape 절에 쓰는 이스케이프 문자 */
  public static final char ESCAPE = '!';

  private LikePattern() {}

  /**
   * 검색어가 "포함"된 값을 찾는 패턴(%검색어%)을 만듭니다.
   */
  public static String contains(String keyword) {
    return "%" + escape(keyword) + "%";
  }

  static String escape(String keyword) {
    StringBuilder escaped = new StringBuilder(keyword.length() + 8);
    for (int i = 0; i < keyword.length(); i++) {
      char c = keyword.charAt(i);
      if (c == ESCAPE || c == '%' || c == '_') {
        escaped.append(ESCAPE);
      }
      escaped.append(c);
    }
    return escaped.toString();
  }
}
