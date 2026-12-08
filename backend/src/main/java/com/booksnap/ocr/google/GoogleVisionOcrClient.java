package com.booksnap.ocr.google;

import com.booksnap.image.PageImage;
import com.booksnap.ocr.OcrClient;
import com.booksnap.ocr.OcrException;
import com.booksnap.ocr.OcrProperties;
import com.booksnap.ocr.OcrResult;
import com.booksnap.ocr.google.VisionApi.AnnotateImageRequest;
import com.booksnap.ocr.google.VisionApi.AnnotateImageResponse;
import com.booksnap.ocr.google.VisionApi.BatchAnnotateImagesRequest;
import com.booksnap.ocr.google.VisionApi.BatchAnnotateImagesResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

/**
 * Google Cloud Vision API로 사진의 글자와 좌표를 읽어 오는 클라이언트입니다.
 *
 * <p>공식 Java 클라이언트(gRPC) 대신 REST 엔드포인트를 WebClient로 직접 호출합니다.
 * 카카오 API를 부르는 방식과 같고, gRPC·protobuf 의존성이 빠져 t2.micro 같은 작은 서버에서도 부담이 적습니다.
 */
public class GoogleVisionOcrClient implements OcrClient {

  /**
   * 응답 본문을 메모리에 담을 수 있는 최대 크기입니다.
   * 책 한 페이지의 OCR 응답은 글자마다 좌표가 붙어 수 MB까지 커지는데,
   * WebClient 기본 한도(256KB)로는 DataBufferLimitException이 나므로 넉넉히 올려 둡니다.
   */
  private static final int MAX_RESPONSE_BYTES = 32 * 1024 * 1024;

  private final WebClient webClient;
  private final String apiKey;
  private final List<String> languageHints;
  private final Duration timeout;

  public GoogleVisionOcrClient(OcrProperties.Google props) {
    if (props.apiKey() == null || props.apiKey().isBlank()) {
      throw new IllegalStateException("OCR_PROVIDER=google 로 실행하려면 GOOGLE_VISION_API_KEY를 설정해야 합니다.");
    }
    this.apiKey = props.apiKey().trim();
    this.languageHints = props.languageHints();
    this.timeout = Duration.ofSeconds(props.timeoutSeconds());
    this.webClient =
        WebClient.builder()
            .baseUrl(props.endpoint())
            .codecs(codecs -> codecs.defaultCodecs().maxInMemorySize(MAX_RESPONSE_BYTES))
            .build();
  }

  @Override
  public OcrResult recognize(PageImage image) {
    String base64 = Base64.getEncoder().encodeToString(image.bytes());
    BatchAnnotateImagesRequest request =
        new BatchAnnotateImagesRequest(List.of(AnnotateImageRequest.documentText(base64, languageHints)));

    BatchAnnotateImagesResponse response;
    try {
      response =
          webClient
              .post()
              .uri("/v1/images:annotate")
              // API 키는 URL(?key=) 대신 헤더로 보냅니다. URL은 접근 로그 등에 남기 쉽습니다.
              .header("X-Goog-Api-Key", apiKey)
              .contentType(MediaType.APPLICATION_JSON)
              .accept(MediaType.APPLICATION_JSON)
              .bodyValue(request)
              .retrieve()
              .bodyToMono(BatchAnnotateImagesResponse.class)
              .block(timeout);
    } catch (WebClientResponseException e) {
      // 키가 틀렸거나(400/403), Vision API를 켜지 않았거나, 할당량을 넘긴 경우 등
      throw new OcrException(
          "Google Vision 요청이 거부되었습니다 (HTTP " + e.getStatusCode().value() + "): "
              + abbreviate(e.getResponseBodyAsString()),
          e);
    } catch (RuntimeException e) {
      // 연결 실패, 응답 시간 초과 등
      throw new OcrException("Google Vision 호출에 실패했습니다: " + e.getMessage(), e);
    }

    if (response == null || response.responses() == null || response.responses().isEmpty()) {
      return OcrResult.empty();
    }
    AnnotateImageResponse first = response.responses().get(0);
    if (first.error() != null && first.error().message() != null) {
      // HTTP 200이어도 이미지 단위로 실패하면 error가 채워져 옵니다.
      throw new OcrException("Google Vision이 이미지를 처리하지 못했습니다: " + first.error().message());
    }
    return VisionResponseMapper.toResult(first, image.width(), image.height());
  }

  private static String abbreviate(String body) {
    if (body == null) {
      return "";
    }
    String oneLine = body.replaceAll("\\s+", " ").trim();
    return oneLine.length() <= 300 ? oneLine : oneLine.substring(0, 300) + "...";
  }
}
