package com.booksnap.storage.local;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 로컬 저장소의 이미지 URL에 붙이는 서명을 만들고 검증합니다.
 *
 * <p>S3 presigned URL과 같은 아이디어입니다. URL에 만료 시각과 HMAC 서명을 넣어 두면,
 * 앱은 토큰 헤더 없이 URL만으로 이미지를 받을 수 있고, URL을 추측하거나 만료 시각을 고친 요청은 거부됩니다.
 */
public final class UrlSigner {

  private static final String ALGORITHM = "HmacSHA256";

  private final SecretKeySpec key;

  public UrlSigner(String secret) {
    if (secret == null || secret.isBlank()) {
      throw new IllegalArgumentException("URL 서명에 쓸 비밀키가 비어 있습니다.");
    }
    // JWT 서명과 같은 비밀키를 받더라도 용도가 섞이지 않도록 접두사를 붙여 별도의 키로 씁니다.
    this.key = new SecretKeySpec(("booksnap:file-url:" + secret).getBytes(StandardCharsets.UTF_8), ALGORITHM);
  }

  /**
   * 객체 키와 만료 시각(epoch 초)에 대한 서명을 16진수 문자열로 반환합니다.
   */
  public String sign(String objectKey, long expiresAtEpochSecond) {
    try {
      Mac mac = Mac.getInstance(ALGORITHM);
      mac.init(key);
      byte[] signature = mac.doFinal((objectKey + "\n" + expiresAtEpochSecond).getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(signature);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("URL 서명을 만들 수 없습니다.", e);
    }
  }

  /**
   * 서명이 맞고 아직 만료되지 않았는지 확인합니다.
   */
  public boolean verify(String objectKey, long expiresAtEpochSecond, String signature, Instant now) {
    if (objectKey == null || signature == null || now.getEpochSecond() > expiresAtEpochSecond) {
      return false;
    }
    byte[] expected = sign(objectKey, expiresAtEpochSecond).getBytes(StandardCharsets.US_ASCII);
    byte[] actual = signature.getBytes(StandardCharsets.US_ASCII);
    // 응답 시간으로 서명을 추측하지 못하도록 상수 시간 비교를 씁니다.
    return MessageDigest.isEqual(expected, actual);
  }
}
