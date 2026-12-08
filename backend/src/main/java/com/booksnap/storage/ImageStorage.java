package com.booksnap.storage;

import com.booksnap.image.ImageType;

/**
 * 책 페이지 사진을 보관하는 저장소입니다.
 *
 * <p>구현은 두 가지입니다. {@code booksnap.storage.type} 설정으로 고릅니다.
 * <ul>
 *   <li>{@code s3}: AWS S3 버킷 (운영용)</li>
 *   <li>{@code local}: 서버 디스크 (AWS 계정 없이 개발할 때 쓰는 기본값)</li>
 * </ul>
 *
 * <p>DB에는 URL이 아니라 객체 키만 저장하고, 응답을 만들 때 {@link #accessUrl(String)}로
 * 일정 시간만 유효한 URL을 만들어 내려줍니다. 덕분에 버킷을 비공개로 둘 수 있습니다.
 */
public interface ImageStorage {

  /**
   * 이미지를 저장하고 객체 키를 반환합니다.
   *
   * @throws StorageException 저장에 실패한 경우
   */
  String store(Long userId, byte[] content, ImageType type);

  /**
   * 앱이 바로 내려받을 수 있는, 만료 시간이 있는 URL을 만듭니다.
   */
  String accessUrl(String key);

  /**
   * 이미지를 삭제합니다. 이미 없는 키라면 아무 일도 하지 않습니다.
   *
   * @throws StorageException 삭제에 실패한 경우
   */
  void delete(String key);
}
