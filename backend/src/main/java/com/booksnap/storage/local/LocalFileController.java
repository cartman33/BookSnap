package com.booksnap.storage.local;

import com.booksnap.image.ImageType;
import com.booksnap.storage.ImageKeys;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 로컬 저장소에 보관한 이미지를 내려주는 컨트롤러입니다. (저장소가 local일 때만 등록됩니다.)
 *
 * <p>이 경로는 JWT 인증 없이 열려 있고, 대신 URL에 포함된 서명과 만료 시각으로 접근을 검증합니다.
 * S3 presigned URL과 같은 방식이라 앱에서는 저장소 종류와 상관없이 URL만 넘기면 이미지를 볼 수 있습니다.
 */
@RestController
@ConditionalOnProperty(prefix = "booksnap.storage", name = "type", havingValue = "local", matchIfMissing = true)
public class LocalFileController {

  private static final String PATH_PREFIX = "/files/";

  private final LocalImageStorage storage;

  public LocalFileController(LocalImageStorage storage) {
    this.storage = storage;
  }

  @GetMapping(PATH_PREFIX + "**")
  public ResponseEntity<Resource> serve(
      HttpServletRequest request, @RequestParam("exp") long exp, @RequestParam("sig") String sig) {
    String prefix = request.getContextPath() + PATH_PREFIX;
    String uri = request.getRequestURI();
    String key = uri.startsWith(prefix) ? uri.substring(prefix.length()) : "";

    Optional<ImageType> type = ImageKeys.typeOf(key);
    if (type.isEmpty() || !storage.isValidSignature(key, exp, sig)) {
      // 키 형식이 틀렸거나, 서명이 맞지 않거나, 만료된 URL
      return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    Path file = storage.resolve(key);
    if (!Files.isRegularFile(file)) {
      return ResponseEntity.notFound().build();
    }

    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(type.get().mimeType()))
        .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePrivate())
        .body(new FileSystemResource(file));
  }
}
