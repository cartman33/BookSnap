package com.booksnap.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.booksnap.image.ImageType;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ImageKeysTest {

  private static final LocalDate DATE = LocalDate.of(2026, 3, 9);

  @Test
  @DisplayName("users/{userId}/{yyyy}/{MM}/{uuid}.{확장자} 형식의 키를 만든다")
  void generatesKeyInExpectedFormat() {
    String key = ImageKeys.generate(7L, ImageType.JPEG, DATE);

    assertTrue(key.matches("users/7/2026/03/[0-9a-f]{32}\\.jpg"), key);
    assertTrue(ImageKeys.isValid(key));
    assertEquals(Optional.of(ImageType.JPEG), ImageKeys.typeOf(key));
    assertNotEquals(key, ImageKeys.generate(7L, ImageType.JPEG, DATE), "키는 매번 달라야 한다");
    assertTrue(ImageKeys.generate(7L, ImageType.PNG, DATE).endsWith(".png"));
  }

  @Test
  @DisplayName("키에 들어 있는 사용자 ID로 소유자를 확인한다")
  void checksOwnership() {
    String key = ImageKeys.generate(12L, ImageType.JPEG, DATE);

    assertTrue(ImageKeys.isOwnedBy(key, 12L));
    assertFalse(ImageKeys.isOwnedBy(key, 1L), "ID의 앞자리만 같은 다른 사용자");
    assertFalse(ImageKeys.isOwnedBy(key, 123L));
    assertFalse(ImageKeys.isOwnedBy(key, null));
    assertFalse(ImageKeys.isOwnedBy(null, 12L));
  }

  @Test
  @DisplayName("형식에서 벗어난 키(경로 조작 포함)는 거부한다")
  void rejectsMalformedKeys() {
    String uuid = "0123456789abcdef0123456789abcdef";

    assertFalse(ImageKeys.isValid(null));
    assertFalse(ImageKeys.isValid(""));
    assertFalse(ImageKeys.isValid("users/1/../2/2026/03/" + uuid + ".jpg"));
    assertFalse(ImageKeys.isValid("users/1/2026/03/../../../../etc/passwd"));
    assertFalse(ImageKeys.isValid("/users/1/2026/03/" + uuid + ".jpg"));
    assertFalse(ImageKeys.isValid("users/1/2026/03/" + uuid + ".gif"));
    assertFalse(ImageKeys.isValid("users/1/2026/03/" + uuid.toUpperCase() + ".jpg"));
    assertFalse(ImageKeys.isValid("users/0/2026/03/" + uuid + ".jpg"));
    assertFalse(ImageKeys.isValid("users/1/2026/03/" + uuid + ".jpg?x=1"));
    assertFalse(ImageKeys.isValid("users/1/2026/03/" + uuid + ".jpg\n"));
    assertEquals(Optional.empty(), ImageKeys.typeOf("users/1/2026/03/evil.jpg"));
  }
}
