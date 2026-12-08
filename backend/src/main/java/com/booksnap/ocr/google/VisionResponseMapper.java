package com.booksnap.ocr.google;

import com.booksnap.ocr.BoundingBox;
import com.booksnap.ocr.OcrResult;
import com.booksnap.ocr.OcrWord;
import com.booksnap.ocr.google.VisionApi.AnnotateImageResponse;
import com.booksnap.ocr.google.VisionApi.Block;
import com.booksnap.ocr.google.VisionApi.BoundingPoly;
import com.booksnap.ocr.google.VisionApi.NormalizedVertex;
import com.booksnap.ocr.google.VisionApi.Page;
import com.booksnap.ocr.google.VisionApi.Paragraph;
import com.booksnap.ocr.google.VisionApi.Symbol;
import com.booksnap.ocr.google.VisionApi.TextAnnotation;
import com.booksnap.ocr.google.VisionApi.Vertex;
import com.booksnap.ocr.google.VisionApi.Word;
import java.util.ArrayList;
import java.util.List;

/**
 * Vision API 응답(페이지 → 블록 → 문단 → 단어 → 글자)을 앱이 쓰기 쉬운 단어 목록으로 펼칩니다.
 *
 * <ul>
 *   <li>좌표: 꼭짓점 4개짜리 다각형을 감싸는 직사각형으로 바꾸고, 페이지 크기로 나눠 0~1 비율로 만듭니다.</li>
 *   <li>띄어쓰기: 단어 마지막 글자에 붙은 detectedBreak를 보고 단어 뒤에 붙일 문자열을 정합니다.</li>
 * </ul>
 */
final class VisionResponseMapper {

  private VisionResponseMapper() {}

  /**
   * @param response    이미지 한 장에 대한 Vision 응답
   * @param imageWidth  응답에 페이지 크기가 없을 때 대신 쓸 이미지 가로 픽셀 수
   * @param imageHeight 응답에 페이지 크기가 없을 때 대신 쓸 이미지 세로 픽셀 수
   */
  static OcrResult toResult(AnnotateImageResponse response, int imageWidth, int imageHeight) {
    if (response == null || response.fullTextAnnotation() == null) {
      return OcrResult.empty();
    }
    TextAnnotation annotation = response.fullTextAnnotation();

    List<OcrWord> words = new ArrayList<>();
    int paragraphIndex = 0;
    for (Page page : orEmpty(annotation.pages())) {
      int pageWidth = positiveOr(page.width(), imageWidth);
      int pageHeight = positiveOr(page.height(), imageHeight);
      for (Block block : orEmpty(page.blocks())) {
        for (Paragraph paragraph : orEmpty(block.paragraphs())) {
          int sizeBefore = words.size();
          for (Word word : orEmpty(paragraph.words())) {
            OcrWord mapped = toWord(word, pageWidth, pageHeight, paragraphIndex);
            if (mapped != null) {
              words.add(mapped);
            }
          }
          if (words.size() > sizeBefore) {
            // 문단의 마지막 단어 뒤는 break 정보가 없더라도 문단 끝으로 표시합니다.
            int lastIndex = words.size() - 1;
            OcrWord last = words.get(lastIndex);
            words.set(lastIndex, new OcrWord(last.text(), last.box(), OcrWord.PARAGRAPH_BREAK, last.paragraph()));
            paragraphIndex++;
          }
        }
      }
    }

    String text = annotation.text() != null ? annotation.text().strip() : joinWords(words);
    return new OcrResult(text, words);
  }

  private static OcrWord toWord(Word word, int pageWidth, int pageHeight, int paragraphIndex) {
    StringBuilder text = new StringBuilder();
    String breakType = null;
    for (Symbol symbol : orEmpty(word.symbols())) {
      if (symbol.text() != null) {
        text.append(symbol.text());
      }
      if (symbol.property() != null
          && symbol.property().detectedBreak() != null
          && symbol.property().detectedBreak().type() != null) {
        breakType = symbol.property().detectedBreak().type();
      }
    }
    if (text.length() == 0) {
      return null;
    }
    BoundingBox box = toBox(word.boundingBox(), pageWidth, pageHeight);
    if (box == null) {
      return null;
    }
    return new OcrWord(text.toString(), box, separatorFor(breakType), paragraphIndex);
  }

  /**
   * Vision의 끊김 종류를 단어 뒤에 붙일 문자열로 바꿉니다.
   */
  static String separatorFor(String breakType) {
    if (breakType == null) {
      return OcrWord.JOIN; // 끊김 없음: 다음 단어(문장 부호 등)와 붙여 씁니다.
    }
    switch (breakType) {
      case "SPACE":
      case "SURE_SPACE":
      case "EOL_SURE_SPACE": // 줄이 바뀌었지만 같은 문단: 이어 붙일 때는 띄어쓰기로 취급합니다.
        return OcrWord.SPACE;
      case "LINE_BREAK": // 문단이 끝나는 줄바꿈
        return OcrWord.PARAGRAPH_BREAK;
      case "HYPHEN": // 줄 끝에서 하이픈으로 잘린 단어: 다음 줄의 조각과 그대로 붙입니다.
      default:
        return OcrWord.JOIN;
    }
  }

  private static BoundingBox toBox(BoundingPoly poly, int pageWidth, int pageHeight) {
    if (poly == null) {
      return null;
    }
    double minX = Double.MAX_VALUE;
    double minY = Double.MAX_VALUE;
    double maxX = -Double.MAX_VALUE;
    double maxY = -Double.MAX_VALUE;

    List<NormalizedVertex> normalized = orEmpty(poly.normalizedVertices());
    List<Vertex> pixels = orEmpty(poly.vertices());
    if (!normalized.isEmpty()) {
      for (NormalizedVertex vertex : normalized) {
        double x = vertex.x() == null ? 0 : vertex.x();
        double y = vertex.y() == null ? 0 : vertex.y();
        minX = Math.min(minX, x);
        maxX = Math.max(maxX, x);
        minY = Math.min(minY, y);
        maxY = Math.max(maxY, y);
      }
    } else if (!pixels.isEmpty() && pageWidth > 0 && pageHeight > 0) {
      for (Vertex vertex : pixels) {
        // 좌표가 0이면 JSON에서 필드가 생략되어 null로 들어옵니다.
        double x = (vertex.x() == null ? 0 : vertex.x()) / (double) pageWidth;
        double y = (vertex.y() == null ? 0 : vertex.y()) / (double) pageHeight;
        minX = Math.min(minX, x);
        maxX = Math.max(maxX, x);
        minY = Math.min(minY, y);
        maxY = Math.max(maxY, y);
      }
    } else {
      return null;
    }

    // 사진 가장자리를 살짝 벗어난 좌표는 이미지 안쪽으로 잘라 냅니다.
    minX = clamp(minX);
    maxX = clamp(maxX);
    minY = clamp(minY);
    maxY = clamp(maxY);
    if (maxX <= minX || maxY <= minY) {
      return null;
    }
    return new BoundingBox(round(minX), round(minY), round(maxX - minX), round(maxY - minY));
  }

  private static String joinWords(List<OcrWord> words) {
    StringBuilder text = new StringBuilder();
    for (OcrWord word : words) {
      text.append(word.text()).append(word.separator());
    }
    return text.toString().strip();
  }

  private static int positiveOr(Integer value, int fallback) {
    return (value != null && value > 0) ? value : fallback;
  }

  private static double clamp(double value) {
    return Math.max(0.0, Math.min(1.0, value));
  }

  /** 응답 크기를 줄이기 위해 소수점 다섯째 자리까지만 남깁니다. (4000px 이미지에서도 0.04px 오차) */
  private static double round(double value) {
    return Math.round(value * 100_000.0) / 100_000.0;
  }

  private static <T> List<T> orEmpty(List<T> list) {
    return list == null ? List.of() : list;
  }
}
