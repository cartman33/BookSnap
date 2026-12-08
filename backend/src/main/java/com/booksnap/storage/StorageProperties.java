package com.booksnap.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 이미지 저장소 설정입니다. application.yml의 'booksnap.storage' 접두사와 매핑됩니다.
 *
 * @param type  저장소 종류 (local | s3)
 * @param local 로컬 디스크 저장소 설정
 * @param s3    AWS S3 저장소 설정
 */
@ConfigurationProperties(prefix = "booksnap.storage")
public record StorageProperties(String type, Local local, S3 s3) {

  private static final long DEFAULT_URL_TTL_SECONDS = 3600;

  public StorageProperties {
    if (type == null || type.isBlank()) {
      type = "local";
    }
    if (local == null) {
      local = new Local(null, 0, null);
    }
    if (s3 == null) {
      s3 = new S3(null, null, 0);
    }
  }

  /**
   * @param dir           이미지를 저장할 디렉터리
   * @param urlTtlSeconds 서명된 이미지 URL의 유효 시간(초)
   * @param publicBaseUrl 이미지 URL 앞에 붙일 서버 주소. 비워 두면 요청이 들어온 주소를 씁니다.
   */
  public record Local(String dir, long urlTtlSeconds, String publicBaseUrl) {
    public Local {
      if (dir == null || dir.isBlank()) {
        dir = "./data/images";
      }
      if (urlTtlSeconds <= 0) {
        urlTtlSeconds = DEFAULT_URL_TTL_SECONDS;
      }
    }
  }

  /**
   * @param bucket            버킷 이름
   * @param region            버킷 리전 (예: ap-northeast-2)
   * @param presignTtlSeconds presigned URL의 유효 시간(초)
   */
  public record S3(String bucket, String region, long presignTtlSeconds) {
    public S3 {
      if (region == null || region.isBlank()) {
        region = "ap-northeast-2";
      }
      if (presignTtlSeconds <= 0) {
        presignTtlSeconds = DEFAULT_URL_TTL_SECONDS;
      }
    }
  }
}
