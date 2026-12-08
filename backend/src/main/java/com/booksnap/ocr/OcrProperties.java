package com.booksnap.ocr;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * OCR 설정입니다. application.yml의 'booksnap.ocr' 접두사와 매핑됩니다.
 *
 * @param provider OCR 구현 (mock | google)
 * @param google   Google Cloud Vision 설정
 */
@ConfigurationProperties(prefix = "booksnap.ocr")
public record OcrProperties(String provider, Google google) {

  public OcrProperties {
    if (provider == null || provider.isBlank()) {
      provider = "mock";
    }
    if (google == null) {
      google = new Google(null, null, null, 0);
    }
  }

  /**
   * @param apiKey         Vision API를 쓸 수 있는 API 키
   * @param endpoint       API 주소 (기본값 https://vision.googleapis.com)
   * @param languageHints  인식 언어 힌트 (예: ko, en). 비워 두면 자동 판별합니다.
   * @param timeoutSeconds 응답 대기 시간(초)
   */
  public record Google(String apiKey, String endpoint, List<String> languageHints, long timeoutSeconds) {
    public Google {
      if (endpoint == null || endpoint.isBlank()) {
        endpoint = "https://vision.googleapis.com";
      }
      languageHints =
          languageHints == null
              ? List.of()
              : languageHints.stream().map(String::trim).filter(hint -> !hint.isEmpty()).toList();
      if (timeoutSeconds <= 0) {
        timeoutSeconds = 20;
      }
    }
  }
}
