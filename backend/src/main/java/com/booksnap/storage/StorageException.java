package com.booksnap.storage;

/**
 * 이미지 저장소(S3, 로컬 디스크) 작업이 실패했을 때 던지는 예외입니다.
 */
public class StorageException extends RuntimeException {

  public StorageException(String message, Throwable cause) {
    super(message, cause);
  }
}
