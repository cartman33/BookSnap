package com.booksnap.ocr.google;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.booksnap.image.ImageType;
import com.booksnap.image.PageImage;
import com.booksnap.ocr.OcrException;
import com.booksnap.ocr.OcrProperties;
import com.booksnap.ocr.OcrResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Vision API 흉내를 내는 로컬 HTTP 서버를 띄워, 클라이언트가 보내는 요청과 응답 처리를 검증합니다.
 * (실제 Google 서버는 호출하지 않습니다.)
 */
class GoogleVisionOcrClientTest {

  private static final byte[] IMAGE_BYTES = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};

  private final ObjectMapper objectMapper = new ObjectMapper();
  private final AtomicReference<String> receivedApiKey = new AtomicReference<>();
  private final AtomicReference<String> receivedContentType = new AtomicReference<>();
  private final AtomicReference<String> receivedBody = new AtomicReference<>();

  private HttpServer server;
  private volatile int responseStatus = 200;
  private volatile String responseBody = "{}";

  @BeforeEach
  void startFakeVisionServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/v1/images:annotate",
        exchange -> {
          receivedApiKey.set(exchange.getRequestHeaders().getFirst("X-Goog-Api-Key"));
          receivedContentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
          receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));

          byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
          exchange.sendResponseHeaders(responseStatus, body.length);
          exchange.getResponseBody().write(body);
          exchange.close();
        });
    server.start();
  }

  @AfterEach
  void stopFakeVisionServer() {
    server.stop(0);
  }

  private GoogleVisionOcrClient client(List<String> languageHints) {
    String endpoint = "http://127.0.0.1:" + server.getAddress().getPort();
    return new GoogleVisionOcrClient(new OcrProperties.Google("test-api-key", endpoint, languageHints, 5));
  }

  private static PageImage image() {
    return new PageImage(IMAGE_BYTES, ImageType.JPEG, 1000, 1500);
  }

  private String fixture() throws IOException {
    try (InputStream in = getClass().getResourceAsStream("/vision/document-text-response.json")) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  @Test
  @DisplayName("이미지를 base64로 담아 DOCUMENT_TEXT_DETECTION을 요청하고, 응답을 단어 목록으로 바꾼다")
  void sendsAnnotateRequestAndMapsResponse() throws IOException {
    responseBody = fixture();

    OcrResult result = client(List.of("ko")).recognize(image());

    assertEquals(10, result.words().size());
    assertEquals("오늘도", result.words().get(0).text());

    assertEquals("test-api-key", receivedApiKey.get(), "API 키는 헤더로 보낸다");
    assertTrue(receivedContentType.get().startsWith("application/json"));
    JsonNode request = objectMapper.readTree(receivedBody.get()).get("requests").get(0);
    assertEquals(Base64.getEncoder().encodeToString(IMAGE_BYTES), request.get("image").get("content").asText());
    assertEquals("DOCUMENT_TEXT_DETECTION", request.get("features").get(0).get("type").asText());
    assertEquals("ko", request.get("imageContext").get("languageHints").get(0).asText());
  }

  @Test
  @DisplayName("글자가 없는 사진이면(빈 응답) 빈 결과를 돌려준다")
  void returnsEmptyResultForImageWithoutText() {
    responseBody = "{\"responses\": [{}]}";

    OcrResult result = client(List.of()).recognize(image());

    assertTrue(result.words().isEmpty());
    assertEquals("", result.text());
  }

  @Test
  @DisplayName("API 키가 거부되면(HTTP 403) OcrException을 던진다")
  void throwsWhenRequestIsRejected() {
    responseStatus = 403;
    responseBody = "{\"error\": {\"code\": 403, \"message\": \"API key not valid.\", \"status\": \"PERMISSION_DENIED\"}}";

    OcrException e = assertThrows(OcrException.class, () -> client(List.of()).recognize(image()));

    assertTrue(e.getMessage().contains("403"), e.getMessage());
    assertTrue(e.getMessage().contains("API key not valid"), e.getMessage());
  }

  @Test
  @DisplayName("HTTP 200이어도 이미지 단위 오류가 있으면 OcrException을 던진다")
  void throwsWhenImageLevelErrorIsReturned() {
    responseBody = "{\"responses\": [{\"error\": {\"code\": 3, \"message\": \"Bad image data.\"}}]}";

    OcrException e = assertThrows(OcrException.class, () -> client(List.of()).recognize(image()));

    assertTrue(e.getMessage().contains("Bad image data"), e.getMessage());
  }

  @Test
  @DisplayName("API 키 없이는 클라이언트를 만들 수 없다")
  void requiresApiKey() {
    OcrProperties.Google withoutKey = new OcrProperties.Google(" ", null, null, 0);

    assertThrows(IllegalStateException.class, () -> new GoogleVisionOcrClient(withoutKey));
  }
}
