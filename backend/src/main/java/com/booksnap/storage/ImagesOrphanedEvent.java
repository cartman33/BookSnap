package com.booksnap.storage;

import java.util.List;

/**
 * 기록이나 서재 도서가 삭제되어, 더 이상 어떤 기록도 가리키지 않게 된 이미지들을 알리는 이벤트입니다.
 * DB 트랜잭션이 커밋된 뒤 {@link ImageCleanupListener}가 저장소에서 실제 파일을 지웁니다.
 */
public record ImagesOrphanedEvent(List<String> imageKeys) {

  public ImagesOrphanedEvent {
    imageKeys = List.copyOf(imageKeys);
  }
}
