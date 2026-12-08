package com.booksnap.ocr.google;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * Google Cloud Vision REST API({@code POST /v1/images:annotate})의 요청/응답 본문 모델입니다.
 * 이름과 구조는 Vision API 레퍼런스의 JSON 표현을 그대로 따르되, 이 프로젝트가 쓰는 필드만 옮겼습니다.
 *
 * @see <a href="https://cloud.google.com/vision/docs/reference/rest/v1/images/annotate">images.annotate</a>
 */
public final class VisionApi {

  /** 책 페이지처럼 글자가 빽빽한 이미지에 맞는 OCR 기능 */
  public static final String DOCUMENT_TEXT_DETECTION = "DOCUMENT_TEXT_DETECTION";

  private VisionApi() {}

  // ---------------------------------------------------------------- 요청

  public record BatchAnnotateImagesRequest(List<AnnotateImageRequest> requests) {}

  /**
   * 이미지 한 장에 대한 요청입니다. 이미지 내용(base64), 사용할 기능, 부가 정보로 이루어집니다.
   */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record AnnotateImageRequest(Image image, List<Feature> features, ImageContext imageContext) {

    /**
     * 문서 텍스트 인식(DOCUMENT_TEXT_DETECTION) 요청을 만듭니다.
     *
     * @param base64Image   base64로 인코딩한 이미지 내용
     * @param languageHints 언어 힌트. 비어 있으면 imageContext를 보내지 않아 자동 판별에 맡깁니다.
     */
    public static AnnotateImageRequest documentText(String base64Image, List<String> languageHints) {
      ImageContext context =
          (languageHints == null || languageHints.isEmpty()) ? null : new ImageContext(languageHints);
      return new AnnotateImageRequest(
          new Image(base64Image), List.of(new Feature(DOCUMENT_TEXT_DETECTION)), context);
    }
  }

  public record Image(String content) {}

  public record Feature(String type) {}

  public record ImageContext(List<String> languageHints) {}

  // ---------------------------------------------------------------- 응답

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record BatchAnnotateImagesResponse(List<AnnotateImageResponse> responses) {}

  /**
   * 이미지 한 장에 대한 응답입니다. 글자가 없으면 fullTextAnnotation이 없고, 처리에 실패하면 error가 채워집니다.
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record AnnotateImageResponse(TextAnnotation fullTextAnnotation, Status error) {}

  /** 페이지 → 블록 → 문단 → 단어 → 글자(symbol) 순으로 내려가는 구조화된 OCR 결과 */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record TextAnnotation(List<Page> pages, String text) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Page(Integer width, Integer height, List<Block> blocks) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Block(List<Paragraph> paragraphs) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Paragraph(List<Word> words) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Word(BoundingPoly boundingBox, List<Symbol> symbols) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Symbol(String text, TextProperty property) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record TextProperty(DetectedBreak detectedBreak) {}

  /**
   * 글자 뒤에서 감지된 끊김입니다.
   * type: SPACE, SURE_SPACE(넓은 공백), EOL_SURE_SPACE(줄바꿈), HYPHEN(줄 끝 하이픈), LINE_BREAK(문단 끝)
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record DetectedBreak(String type) {}

  /**
   * 글자 영역을 감싸는 다각형(보통 꼭짓점 4개)입니다.
   * 픽셀 좌표(vertices) 또는 0~1 비율 좌표(normalizedVertices) 중 하나로 옵니다.
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record BoundingPoly(List<Vertex> vertices, List<NormalizedVertex> normalizedVertices) {}

  /** 픽셀 좌표. 값이 0이면 JSON에서 필드가 아예 빠지므로 null일 수 있습니다. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Vertex(Integer x, Integer y) {}

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record NormalizedVertex(Double x, Double y) {}

  /** google.rpc.Status */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Status(Integer code, String message) {}
}
