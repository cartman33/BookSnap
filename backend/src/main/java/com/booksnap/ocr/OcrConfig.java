package com.booksnap.ocr;

import com.booksnap.ocr.google.GoogleVisionOcrClient;
import com.booksnap.ocr.mock.MockOcrClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * booksnap.ocr.provider 값에 따라 OCR 구현을 골라 등록합니다.
 */
@Configuration
@EnableConfigurationProperties(OcrProperties.class)
public class OcrConfig {

  private static final Logger log = LoggerFactory.getLogger(OcrConfig.class);

  @Bean
  @ConditionalOnProperty(prefix = "booksnap.ocr", name = "provider", havingValue = "google")
  public OcrClient googleVisionOcrClient(OcrProperties props) {
    log.info("OCR: Google Cloud Vision ({})", props.google().endpoint());
    return new GoogleVisionOcrClient(props.google());
  }

  @Bean
  @ConditionalOnProperty(prefix = "booksnap.ocr", name = "provider", havingValue = "mock", matchIfMissing = true)
  public OcrClient mockOcrClient() {
    log.warn("OCR: mock 구현을 사용합니다. 어떤 사진이든 예시 문장이 인식 결과로 나옵니다. (실제 인식: OCR_PROVIDER=google)");
    return new MockOcrClient();
  }
}
