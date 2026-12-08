package com.booksnap.scan.web;

import com.booksnap.scan.service.ScanService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 책 페이지 사진 업로드와 OCR(문장 추출) API를 제공하는 컨트롤러입니다.
 */
@RestController
@RequestMapping("/api/scans")
public class ScanController {

  private final ScanService scanService;

  public ScanController(ScanService scanService) {
    this.scanService = scanService;
  }

  /**
   * 촬영한 페이지 사진을 올립니다. (multipart/form-data, 필드 이름: image)
   * 사진을 저장소에 올리고, OCR로 읽은 글자와 좌표를 함께 반환합니다.
   */
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ScanResponse> scan(
      @AuthenticationPrincipal Long userId, @RequestParam("image") MultipartFile image) {
    return ResponseEntity.status(HttpStatus.CREATED).body(scanService.scan(userId, image));
  }

  /**
   * 기록으로 저장하지 않고 화면을 벗어났을 때, 올려 둔 사진을 지웁니다.
   */
  @DeleteMapping
  public ResponseEntity<Void> discard(
      @AuthenticationPrincipal Long userId, @RequestParam("imageKey") String imageKey) {
    scanService.discard(userId, imageKey);
    return ResponseEntity.noContent().build();
  }
}
