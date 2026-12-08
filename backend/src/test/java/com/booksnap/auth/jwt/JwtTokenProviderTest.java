package com.booksnap.auth.jwt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.booksnap.auth.config.JwtProperties;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

  /** Base64로 인코딩한 41바이트 키 */
  private static final String BASE64_SECRET = "Ym9va3NuYXAtdGVzdC1zZWNyZXQtYm9va3NuYXAtdGVzdC1zZWNyZXQ=";

  private static JwtTokenProvider provider(String secret, long ttlSeconds) {
    return new JwtTokenProvider(new JwtProperties("booksnap-test", secret, ttlSeconds, ttlSeconds));
  }

  @Test
  @DisplayName("Access Token과 Refresh Token은 서로의 자리에 쓸 수 없다")
  void distinguishesAccessAndRefreshTokens() {
    JwtTokenProvider provider = provider(BASE64_SECRET, 3600);
    String accessToken = provider.createAccessToken(42L);
    String refreshToken = provider.createRefreshToken(42L);

    assertEquals(Optional.of(42L), provider.parseAccessTokenUserId(accessToken));
    assertEquals(Optional.of(42L), provider.parseRefreshTokenUserId(refreshToken));
    assertTrue(provider.parseAccessTokenUserId(refreshToken).isEmpty(), "Refresh Token으로는 API를 호출할 수 없다");
    assertTrue(provider.parseRefreshTokenUserId(accessToken).isEmpty(), "Access Token으로는 토큰을 갱신할 수 없다");
  }

  @Test
  @DisplayName("만료됐거나 변조됐거나 다른 키로 서명한 토큰은 거부한다")
  void rejectsInvalidTokens() {
    JwtTokenProvider provider = provider(BASE64_SECRET, 3600);
    String token = provider.createAccessToken(42L);
    String expiredToken = provider(BASE64_SECRET, -60).createAccessToken(42L);

    assertTrue(provider.parseAccessTokenUserId(expiredToken).isEmpty(), "만료된 토큰");
    assertTrue(provider.parseAccessTokenUserId(token.substring(0, token.length() - 2) + "xx").isEmpty(), "서명 변조");
    assertTrue(
        provider("another-plain-secret-that-is-at-least-32-bytes", 3600).parseAccessTokenUserId(token).isEmpty(),
        "다른 키로 서명");
    assertTrue(provider.parseAccessTokenUserId("not-a-jwt").isEmpty());
    assertTrue(provider.parseAccessTokenUserId("").isEmpty());
  }

  @Test
  @DisplayName("Base64가 아닌 평문 비밀키(.env.example의 예시 값 포함)로도 서버가 뜬다")
  void acceptsPlainTextSecret() {
    // '_'는 Base64 문자가 아니라서, 예전에는 이 값으로 JwtTokenProvider를 만들 때 예외가 났습니다.
    JwtTokenProvider provider = provider("CHANGE_ME_TO_A_LONG_RANDOM_SECRET_AT_LEAST_32_BYTES", 3600);

    assertEquals(Optional.of(7L), provider.parseAccessTokenUserId(provider.createAccessToken(7L)));
  }

  @Test
  @DisplayName("Base64처럼 보여도 디코딩하면 32바이트가 안 되는 값은 평문 키로 취급한다")
  void treatsShortBase64AsPlainText() {
    // 영문·숫자 40자: Base64로 디코딩하면 30바이트(240비트)라 HMAC 키로 쓸 수 없지만, 평문으로는 40바이트입니다.
    JwtTokenProvider provider = provider("abcdefghijklmnopqrstuvwxyz0123456789ABCD", 3600);

    assertEquals(Optional.of(7L), provider.parseAccessTokenUserId(provider.createAccessToken(7L)));
  }

  @Test
  @DisplayName("32바이트보다 짧은 비밀키는 거부한다")
  void rejectsShortSecret() {
    assertThrows(IllegalStateException.class, () -> provider("too-short", 3600));
    assertThrows(IllegalStateException.class, () -> provider(null, 3600));
  }
}
