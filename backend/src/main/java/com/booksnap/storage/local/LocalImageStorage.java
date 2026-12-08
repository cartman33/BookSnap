package com.booksnap.storage.local;

import com.booksnap.image.ImageType;
import com.booksnap.storage.ImageKeys;
import com.booksnap.storage.ImageStorage;
import com.booksnap.storage.StorageException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * 이미지를 서버 디스크에 저장하는 개발용 저장소입니다.
 * AWS 계정 없이도 촬영 → 업로드 → 조회 흐름을 끝까지 돌려 볼 수 있게 해 줍니다.
 *
 * <p>저장한 이미지는 {@link LocalFileController}가 {@code /files/{key}?exp=..&sig=..} 주소로 내려줍니다.
 */
public class LocalImageStorage implements ImageStorage {

  private final Path root;
  private final UrlSigner signer;
  private final Duration urlTtl;
  private final String publicBaseUrl;
  private final Clock clock;

  public LocalImageStorage(Path root, UrlSigner signer, Duration urlTtl, String publicBaseUrl) {
    this(root, signer, urlTtl, publicBaseUrl, Clock.systemUTC());
  }

  LocalImageStorage(Path root, UrlSigner signer, Duration urlTtl, String publicBaseUrl, Clock clock) {
    this.root = root.toAbsolutePath().normalize();
    this.signer = signer;
    this.urlTtl = urlTtl;
    this.publicBaseUrl = (publicBaseUrl == null || publicBaseUrl.isBlank()) ? null : stripTrailingSlash(publicBaseUrl.trim());
    this.clock = clock;
  }

  @Override
  public String store(Long userId, byte[] content, ImageType type) {
    String key = ImageKeys.generate(userId, type, LocalDate.now(clock.withZone(ZoneOffset.UTC)));
    Path target = resolve(key);
    try {
      Files.createDirectories(target.getParent());
      Files.write(target, content);
      return key;
    } catch (IOException e) {
      throw new StorageException("이미지를 디스크에 저장하지 못했습니다: " + target, e);
    }
  }

  @Override
  public String accessUrl(String key) {
    long expiresAt = clock.instant().plus(urlTtl).getEpochSecond();
    return baseUrl() + "/files/" + key + "?exp=" + expiresAt + "&sig=" + signer.sign(key, expiresAt);
  }

  @Override
  public void delete(String key) {
    try {
      Files.deleteIfExists(resolve(key));
    } catch (IOException e) {
      throw new StorageException("이미지를 삭제하지 못했습니다: " + key, e);
    }
  }

  /**
   * URL의 서명과 만료 시각을 확인합니다.
   */
  public boolean isValidSignature(String key, long expiresAtEpochSecond, String signature) {
    return signer.verify(key, expiresAtEpochSecond, signature, clock.instant());
  }

  /**
   * 키에 해당하는 파일 경로를 반환합니다. 형식에 맞지 않는 키나 저장 디렉터리 밖을 가리키는 키는 거부합니다.
   */
  public Path resolve(String key) {
    if (!ImageKeys.isValid(key)) {
      throw new IllegalArgumentException("이미지 키가 올바르지 않습니다.");
    }
    Path path = root.resolve(key).normalize();
    if (!path.startsWith(root)) {
      throw new IllegalArgumentException("이미지 키가 올바르지 않습니다.");
    }
    return path;
  }

  private String baseUrl() {
    if (publicBaseUrl != null) {
      return publicBaseUrl;
    }
    // 앱이 접속한 주소(예: http://10.0.2.2:9090, http://192.168.0.10:9090)를 그대로 써야
    // 에뮬레이터나 실제 기기에서도 이미지 주소가 열립니다.
    return stripTrailingSlash(ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString());
  }

  private static String stripTrailingSlash(String url) {
    return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
  }
}
