package com.booksnap.common.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LikePatternTest {

  @Test
  @DisplayName("검색어 앞뒤에 %를 붙여 '포함' 검색 패턴을 만든다")
  void wrapsKeyword() {
    assertEquals("%문장%", LikePattern.contains("문장"));
  }

  @Test
  @DisplayName("검색어 안의 와일드카드와 이스케이프 문자는 글자 그대로 찾도록 이스케이프한다")
  void escapesWildcards() {
    assertEquals("%100!%%", LikePattern.contains("100%"));
    assertEquals("%snake!_case%", LikePattern.contains("snake_case"));
    assertEquals("%와!!%", LikePattern.contains("와!"));
    assertEquals("%!%!_!!%", LikePattern.contains("%_!"));
  }
}
