package com.booksnap.scan.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 페이지 사진 업로드 설정입니다. application.yml의 'booksnap.scan' 접두사와 매핑됩니다.
 *
 * @param maxImageBytes 업로드를 허용하는 사진의 최대 크기(바이트)
 */
@ConfigurationProperties(prefix = "booksnap.scan")
public record ScanProperties(long maxImageBytes) {

  private static final long DEFAULT_MAX_IMAGE_BYTES = 6L * 1024 * 1024;

  public ScanProperties {
    if (maxImageBytes <= 0) {
      maxImageBytes = DEFAULT_MAX_IMAGE_BYTES;
    }
  }
}
