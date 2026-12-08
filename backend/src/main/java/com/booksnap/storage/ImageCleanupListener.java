package com.booksnap.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * DB에서 기록이 지워진 뒤 저장소의 이미지 파일을 정리합니다.
 *
 * <p>커밋 이후(AFTER_COMMIT)에 지우는 이유: 트랜잭션이 롤백되면 기록은 그대로 남는데,
 * 파일을 먼저 지워 버리면 사진 없는 기록이 생기기 때문입니다.
 * 파일 삭제가 실패해도 사용자 요청은 이미 성공한 상태이므로 로그만 남깁니다.
 */
@Component
public class ImageCleanupListener {

  private static final Logger log = LoggerFactory.getLogger(ImageCleanupListener.class);

  private final ImageStorage imageStorage;

  public ImageCleanupListener(ImageStorage imageStorage) {
    this.imageStorage = imageStorage;
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  public void onImagesOrphaned(ImagesOrphanedEvent event) {
    for (String key : event.imageKeys()) {
      try {
        imageStorage.delete(key);
      } catch (RuntimeException e) {
        log.warn("이미지 삭제 실패 (key={}). 저장소에 파일이 남아 있을 수 있습니다.", key, e);
      }
    }
  }
}
