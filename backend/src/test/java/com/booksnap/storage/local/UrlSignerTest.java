package com.booksnap.storage.local;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UrlSignerTest {

  private static final String KEY = "users/1/2026/03/0123456789abcdef0123456789abcdef.jpg";
  private static final Instant NOW = Instant.parse("2026-03-09T10:00:00Z");
  private static final long EXPIRES_AT = NOW.plusSeconds(600).getEpochSecond();

  private final UrlSigner signer = new UrlSigner("a-secret-that-is-long-enough-for-tests");

  @Test
  @DisplayName("만료 전의 올바른 서명은 통과한다")
  void acceptsValidSignature() {
    String signature = signer.sign(KEY, EXPIRES_AT);

    assertEquals(64, signature.length(), "HMAC-SHA256을 16진수로 쓰면 64자");
    assertEquals(signature, signer.sign(KEY, EXPIRES_AT), "같은 입력에는 같은 서명");
    assertTrue(signer.verify(KEY, EXPIRES_AT, signature, NOW));
    assertTrue(signer.verify(KEY, EXPIRES_AT, signature, Instant.ofEpochSecond(EXPIRES_AT)), "만료 시각 정각까지는 유효");
  }

  @Test
  @DisplayName("만료된 URL은 거부한다")
  void rejectsExpiredUrl() {
    String signature = signer.sign(KEY, EXPIRES_AT);

    assertFalse(signer.verify(KEY, EXPIRES_AT, signature, Instant.ofEpochSecond(EXPIRES_AT + 1)));
  }

  @Test
  @DisplayName("키나 만료 시각, 서명을 고친 URL은 거부한다")
  void rejectsTamperedUrl() {
    String signature = signer.sign(KEY, EXPIRES_AT);
    String otherKey = "users/2/2026/03/0123456789abcdef0123456789abcdef.jpg";

    assertFalse(signer.verify(otherKey, EXPIRES_AT, signature, NOW), "다른 사용자의 키로 바꿔치기");
    assertFalse(signer.verify(KEY, EXPIRES_AT + 86_400, signature, NOW), "만료 시각을 뒤로 늘리기");
    assertFalse(signer.verify(KEY, EXPIRES_AT, signature.substring(1) + "0", NOW));
    assertFalse(signer.verify(KEY, EXPIRES_AT, "", NOW));
    assertFalse(signer.verify(KEY, EXPIRES_AT, null, NOW));
  }

  @Test
  @DisplayName("비밀키가 다르면 서명도 다르다")
  void dependsOnSecret() {
    UrlSigner other = new UrlSigner("another-secret-that-is-long-enough!!");

    assertNotEquals(signer.sign(KEY, EXPIRES_AT), other.sign(KEY, EXPIRES_AT));
    assertFalse(other.verify(KEY, EXPIRES_AT, signer.sign(KEY, EXPIRES_AT), NOW));
    assertThrows(IllegalArgumentException.class, () -> new UrlSigner(" "));
  }
}
