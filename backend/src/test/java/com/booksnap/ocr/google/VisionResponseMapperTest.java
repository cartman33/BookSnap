package com.booksnap.ocr.google;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.booksnap.ocr.BoundingBox;
import com.booksnap.ocr.OcrResult;
import com.booksnap.ocr.OcrWord;
import com.booksnap.ocr.google.VisionApi.AnnotateImageRequest;
import com.booksnap.ocr.google.VisionApi.AnnotateImageResponse;
import com.booksnap.ocr.google.VisionApi.BatchAnnotateImagesRequest;
import com.booksnap.ocr.google.VisionApi.BatchAnnotateImagesResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Vision API 응답(JSON)을 단어 목록으로 바꾸는 로직을 검증합니다.
 * 픽스처는 실제 DOCUMENT_TEXT_DETECTION 응답의 구조를 줄여서 옮긴 것입니다.
 */
class VisionResponseMapperTest {

  private static final double DELTA = 1e-4;

  /** 알 수 없는 필드를 만나면 실패하는 기본 ObjectMapper: 응답 모델이 모르는 필드를 무시하는지도 함께 검증됩니다. */
  private final ObjectMapper objectMapper = new ObjectMapper();

  private AnnotateImageResponse fixture() throws IOException {
    try (InputStream in = getClass().getResourceAsStream("/vision/document-text-response.json")) {
      BatchAnnotateImagesResponse response = objectMapper.readValue(in, BatchAnnotateImagesResponse.class);
      return response.responses().get(0);
    }
  }

  @Test
  @DisplayName("단어를 읽는 순서대로 펼치고, 글자(symbol)를 이어 붙여 단어 문자열을 만든다")
  void flattensWordsInReadingOrder() throws IOException {
    OcrResult result = VisionResponseMapper.toResult(fixture(), 1000, 1500);

    List<String> texts = result.words().stream().map(OcrWord::text).toList();
    assertEquals(
        List.of("오늘도", "읽었다", ".", "좋은", "문장은", "남는다", "inter", "national", "edition", "42"), texts);
    assertEquals("오늘도 읽었다.\n좋은 문장은 남는다\ninter-\nnational edition\n42", result.text());
  }

  @Test
  @DisplayName("detectedBreak 종류에 따라 단어 뒤에 붙일 문자열을 정한다")
  void mapsBreaksToSeparators() throws IOException {
    OcrResult result = VisionResponseMapper.toResult(fixture(), 1000, 1500);

    List<String> separators = result.words().stream().map(OcrWord::separator).toList();
    assertEquals(
        List.of(
            " ",  // 오늘도 + SPACE
            "",   // 읽었다 + (없음) → 뒤의 마침표와 붙는다
            " ",  // .     + EOL_SURE_SPACE (같은 문단 안의 줄바꿈)
            " ",  // 좋은   + SPACE
            " ",  // 문장은 + SPACE
            "\n", // 남는다 + LINE_BREAK (문단 끝)
            "",   // inter + HYPHEN → 다음 줄의 national과 붙는다
            " ",  // national + SPACE
            "\n", // edition + LINE_BREAK
            "\n"), // 42: break 정보가 없어도 문단의 마지막 단어는 문단 끝으로 표시
        separators);

    // 단어와 separator를 순서대로 이으면 사람이 읽는 문장이 됩니다.
    StringBuilder joined = new StringBuilder();
    result.words().forEach(word -> joined.append(word.text()).append(word.separator()));
    assertEquals("오늘도 읽었다. 좋은 문장은 남는다\ninternational edition\n42\n", joined.toString());
  }

  @Test
  @DisplayName("문단 번호를 0부터 차례로 매긴다")
  void numbersParagraphs() throws IOException {
    OcrResult result = VisionResponseMapper.toResult(fixture(), 1000, 1500);

    List<Integer> paragraphs = result.words().stream().map(OcrWord::paragraph).toList();
    assertEquals(List.of(0, 0, 0, 0, 0, 0, 1, 1, 1, 2), paragraphs);
  }

  @Test
  @DisplayName("픽셀 좌표를 페이지 크기 대비 비율로 바꾼다")
  void normalizesBoundingBoxes() throws IOException {
    OcrResult result = VisionResponseMapper.toResult(fixture(), 1000, 1500);

    // "오늘도": (100,150)-(220,200) / 1000x1500
    BoundingBox first = result.words().get(0).box();
    assertEquals(0.10, first.x(), DELTA);
    assertEquals(0.10, first.y(), DELTA);
    assertEquals(0.12, first.width(), DELTA);
    assertEquals(50 / 1500.0, first.height(), DELTA);
  }

  @Test
  @DisplayName("값이 0이라 생략된 좌표는 0으로 읽고, 이미지 밖으로 나간 좌표는 잘라 낸다")
  void handlesOmittedAndOutOfRangeCoordinates() throws IOException {
    OcrResult result = VisionResponseMapper.toResult(fixture(), 1000, 1500);

    // "inter": x가 생략된 꼭짓점(=0)에서 시작
    BoundingBox inter = result.words().get(6).box();
    assertEquals(0.0, inter.x(), DELTA);
    assertEquals(0.15, inter.width(), DELTA);
    assertEquals(0.6, inter.y(), DELTA);

    // "edition": 오른쪽 끝 x=1010 이 이미지 폭 1000을 넘는다 → 1.0에서 잘린다
    BoundingBox edition = result.words().get(8).box();
    assertEquals(0.35, edition.x(), DELTA);
    assertEquals(1.0, edition.x() + edition.width(), DELTA);

    for (OcrWord word : result.words()) {
      BoundingBox box = word.box();
      assertTrue(box.x() >= 0 && box.y() >= 0, "좌표는 음수가 될 수 없다");
      assertTrue(box.x() + box.width() <= 1.0 + DELTA && box.y() + box.height() <= 1.0 + DELTA, "좌표는 1을 넘지 않는다");
      assertTrue(box.width() > 0 && box.height() > 0, "넓이가 있어야 한다");
    }
  }

  @Test
  @DisplayName("응답에 페이지 크기가 없으면 업로드한 이미지 크기로 나눈다")
  void fallsBackToImageSizeWhenPageSizeIsMissing() {
    VisionApi.Vertex topLeft = new VisionApi.Vertex(200, 400);
    VisionApi.Vertex bottomRight = new VisionApi.Vertex(600, 480);
    VisionApi.Word word =
        new VisionApi.Word(
            new VisionApi.BoundingPoly(List.of(topLeft, bottomRight), null),
            List.of(new VisionApi.Symbol("가", null)));
    VisionApi.Page page =
        new VisionApi.Page(
            null, null, List.of(new VisionApi.Block(List.of(new VisionApi.Paragraph(List.of(word))))));
    AnnotateImageResponse response =
        new AnnotateImageResponse(new VisionApi.TextAnnotation(List.of(page), null), null);

    OcrResult result = VisionResponseMapper.toResult(response, 2000, 1000);

    BoundingBox box = result.words().get(0).box();
    assertEquals(0.1, box.x(), DELTA);
    assertEquals(0.4, box.y(), DELTA);
    assertEquals(0.2, box.width(), DELTA);
    assertEquals(0.08, box.height(), DELTA);
    // 전체 텍스트가 없으면 단어를 이어 붙여 만든다
    assertEquals("가", result.text());
  }

  @Test
  @DisplayName("글자가 없는 사진이면 빈 결과를 돌려준다")
  void returnsEmptyResultWhenNoText() {
    OcrResult result = VisionResponseMapper.toResult(new AnnotateImageResponse(null, null), 1000, 1500);

    assertEquals("", result.text());
    assertTrue(result.words().isEmpty());
  }

  @Test
  @DisplayName("요청 본문은 Vision REST API의 JSON 형식을 따른다")
  void serializesRequestInVisionFormat() {
    BatchAnnotateImagesRequest withoutHints =
        new BatchAnnotateImagesRequest(List.of(AnnotateImageRequest.documentText("QUJD", List.of())));
    JsonNode json = objectMapper.valueToTree(withoutHints).get("requests").get(0);

    assertEquals("QUJD", json.get("image").get("content").asText());
    assertEquals("DOCUMENT_TEXT_DETECTION", json.get("features").get(0).get("type").asText());
    assertFalse(json.has("imageContext"), "언어 힌트가 없으면 imageContext를 보내지 않는다");

    BatchAnnotateImagesRequest withHints =
        new BatchAnnotateImagesRequest(List.of(AnnotateImageRequest.documentText("QUJD", List.of("ko", "en"))));
    JsonNode hinted = objectMapper.valueToTree(withHints).get("requests").get(0);

    assertEquals("ko", hinted.get("imageContext").get("languageHints").get(0).asText());
    assertEquals("en", hinted.get("imageContext").get("languageHints").get(1).asText());
  }
}
