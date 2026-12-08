package com.booksnap.scan.service;

import com.booksnap.common.exception.ApiException;
import com.booksnap.image.PageImage;
import com.booksnap.ocr.OcrClient;
import com.booksnap.ocr.OcrResult;
import com.booksnap.record.domain.RecordRepository;
import com.booksnap.scan.config.ScanProperties;
import com.booksnap.scan.web.ScanResponse;
import com.booksnap.storage.ImageKeys;
import com.booksnap.storage.ImageStorage;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * 촬영한 페이지 사진을 받아 저장소에 올리고, OCR로 글자와 좌표를 읽어 돌려주는 서비스입니다.
 */
@Service
public class ScanService {

  private static final Logger log = LoggerFactory.getLogger(ScanService.class);

  private final ImageStorage imageStorage;
  private final OcrClient ocrClient;
  private final RecordRepository recordRepository;
  private final long maxImageBytes;

  /** 저장소 업로드와 OCR을 동시에 진행하기 위한 OCR 전용 스레드 풀 */
  private final ExecutorService ocrExecutor;

  public ScanService(
      ImageStorage imageStorage,
      OcrClient ocrClient,
      RecordRepository recordRepository,
      ScanProperties properties) {
    this.imageStorage = imageStorage;
    this.ocrClient = ocrClient;
    this.recordRepository = recordRepository;
    this.maxImageBytes = properties.maxImageBytes();

    AtomicInteger sequence = new AtomicInteger();
    this.ocrExecutor =
        Executors.newFixedThreadPool(
            4,
            runnable -> {
              Thread thread = new Thread(runnable, "scan-ocr-" + sequence.incrementAndGet());
              thread.setDaemon(true);
              return thread;
            });
  }

  @PreDestroy
  void shutdown() {
    ocrExecutor.shutdown();
  }

  /**
   * 사진을 저장하고 OCR 결과를 반환합니다.
   *
   * <p>저장소 업로드와 OCR 호출은 서로 기다릴 필요가 없으므로 동시에 진행합니다.
   * 둘 중 하나라도 실패하면 이미 올라간 사진은 지우고 502를 반환합니다. (앱에서 다시 시도)
   */
  public ScanResponse scan(Long userId, MultipartFile file) {
    PageImage image = readImage(file);

    // 1. OCR을 별도 스레드에서 먼저 시작해 두고
    CompletableFuture<OcrResult> ocrFuture =
        CompletableFuture.supplyAsync(() -> ocrClient.recognize(image), ocrExecutor);

    // 2. 그동안 요청 스레드에서 사진을 저장소에 올립니다.
    String imageKey;
    try {
      imageKey = imageStorage.store(userId, image.bytes(), image.type());
    } catch (RuntimeException e) {
      ocrFuture.cancel(true);
      throw ApiException.badGateway("사진을 저장하지 못했습니다. 잠시 후 다시 시도해 주세요.", e);
    }

    // 3. OCR 결과를 기다립니다.
    OcrResult ocr;
    try {
      ocr = ocrFuture.join();
    } catch (CompletionException | CancellationException e) {
      deleteQuietly(imageKey);
      Throwable cause = e.getCause() != null ? e.getCause() : e;
      throw ApiException.badGateway("글자를 인식하지 못했습니다. 잠시 후 다시 시도해 주세요.", cause);
    }

    return new ScanResponse(
        imageKey, imageStorage.accessUrl(imageKey), image.width(), image.height(), ocr.text(), ocr.words());
  }

  /**
   * 기록으로 저장하지 않고 버린 사진을 저장소에서 지웁니다.
   * 내 사진이 아니면 404를 반환하고, 이미 기록에 연결된 사진이면 지우지 않고 그대로 둡니다.
   */
  public void discard(Long userId, String imageKey) {
    if (!ImageKeys.isOwnedBy(imageKey, userId)) {
      throw ApiException.notFound("사진을 찾을 수 없습니다.");
    }
    if (recordRepository.existsByImageKey(imageKey)) {
      return;
    }
    deleteQuietly(imageKey);
  }

  private PageImage readImage(MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw ApiException.badRequest("사진 파일이 비어 있습니다.");
    }
    if (file.getSize() > maxImageBytes) {
      throw ApiException.payloadTooLarge(
          "사진 용량이 너무 큽니다. (최대 " + (maxImageBytes / (1024 * 1024)) + "MB)");
    }
    try {
      return PageImage.read(file.getBytes());
    } catch (IOException e) {
      throw ApiException.badRequest("사진을 읽을 수 없습니다. 다시 촬영해 주세요.");
    }
  }

  private void deleteQuietly(String imageKey) {
    try {
      imageStorage.delete(imageKey);
    } catch (RuntimeException e) {
      log.warn("버려진 사진 삭제 실패 (key={})", imageKey, e);
    }
  }
}
