package com.booksnap.book.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class IsbnTest {

  @Test
  @DisplayName("카카오 API처럼 ISBN-10과 ISBN-13이 공백으로 이어져 오면 ISBN-13을 고른다")
  void prefersIsbn13() {
    assertEquals("9788972218081", Isbn.normalize("8972218081 9788972218081"));
    assertEquals("9788972218081", Isbn.normalize("9788972218081 8972218081"));
  }

  @Test
  @DisplayName("값이 하나뿐이면 그 값을 쓴다")
  void usesSingleValue() {
    assertEquals("9788996991342", Isbn.normalize(" 9788996991342"));
    assertEquals("8972218081", Isbn.normalize("8972218081 "));
    assertEquals("897221808X", Isbn.normalize("897221808X"));
  }

  @Test
  @DisplayName("하이픈은 떼어 낸다")
  void removesHyphens() {
    assertEquals("9788972218081", Isbn.normalize("978-89-7221-808-1"));
  }

  @Test
  @DisplayName("결과는 항상 books.isbn 컬럼 길이(20자) 안에 들어온다")
  void neverExceedsColumnLength() {
    assertNull(Isbn.normalizeOrNull("123456789012345678901"));
    assertEquals("9788972218081", Isbn.normalize("123456789012345678901 9788972218081"));
  }

  @Test
  @DisplayName("ISBN으로 쓸 수 있는 값이 없으면 거부한다")
  void rejectsUnusableValues() {
    assertNull(Isbn.normalizeOrNull(null));
    assertNull(Isbn.normalizeOrNull(""));
    assertNull(Isbn.normalizeOrNull("   "));
    assertNull(Isbn.normalizeOrNull("../etc"));
    assertThrows(IllegalArgumentException.class, () -> Isbn.normalize(" "));
  }
}
