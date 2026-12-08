package com.booksnap.ocr.mock;

import com.booksnap.image.PageImage;
import com.booksnap.ocr.BoundingBox;
import com.booksnap.ocr.OcrClient;
import com.booksnap.ocr.OcrResult;
import com.booksnap.ocr.OcrWord;
import java.util.ArrayList;
import java.util.List;

/**
 * 실제로 글자를 읽지 않고, 정해진 예시 문장을 책 페이지처럼 배치해서 돌려주는 개발용 OCR입니다.
 *
 * <p>Google Vision 키 없이도 촬영 → 문장 선택 → 저장 흐름을 확인할 수 있게 해 줍니다.
 * 어떤 사진을 올려도 같은 결과가 나오므로, 실제 서비스에서는 반드시 {@code OCR_PROVIDER=google}로 바꿔야 합니다.
 */
public class MockOcrClient implements OcrClient {

  /** 문단별 예시 문장. 앞의 한 줄은 지금 보이는 글자가 가짜라는 것을 알려 줍니다. */
  static final List<String> PARAGRAPHS =
      List.of(
          "[예시] 지금은 OCR_PROVIDER=mock 상태라 사진 속 글자 대신 이 예시 문장이 표시됩니다.",
          "책을 읽다 마음에 남는 문장을 만나면 사진으로 찍어 두세요. 문장을 터치하면 아래 입력창에 그대로 담깁니다."
              + " 손가락으로 끌면 여러 단어를 한 번에 고를 수도 있어요!",
          "Google Vision API 키를 넣고 OCR_PROVIDER=google 로 바꾸면 사진 속 글자를 실제로 인식합니다.");

  // 페이지 여백과 글자 크기 (모두 이미지 크기 대비 비율)
  private static final double LEFT = 0.10;
  private static final double RIGHT = 0.90;
  private static final double TOP = 0.14;
  private static final double CHAR_WIDTH = 0.031;
  /** 영문·숫자·기호는 한글의 절반 남짓한 폭으로 잡습니다. */
  private static final double NARROW_CHAR_WIDTH = 0.018;
  private static final double SPACE_WIDTH = 0.014;
  private static final double LINE_HEIGHT = 0.034;
  private static final double LINE_GAP = 0.020;
  private static final double PARAGRAPH_GAP = 0.030;

  @Override
  public OcrResult recognize(PageImage image) {
    List<OcrWord> words = new ArrayList<>();
    StringBuilder fullText = new StringBuilder();

    double y = TOP;
    for (int p = 0; p < PARAGRAPHS.size(); p++) {
      String[] tokens = PARAGRAPHS.get(p).split(" ");
      double x = LEFT;
      for (int i = 0; i < tokens.length; i++) {
        String token = tokens[i];
        double width = Math.min(widthOf(token), RIGHT - LEFT);
        if (x + width > RIGHT + 1e-9) {
          // 줄 끝을 넘으면 다음 줄로 내립니다.
          x = LEFT;
          y += LINE_HEIGHT + LINE_GAP;
        }
        boolean lastInParagraph = i == tokens.length - 1;
        String separator = lastInParagraph ? OcrWord.PARAGRAPH_BREAK : OcrWord.SPACE;
        words.add(new OcrWord(token, new BoundingBox(round(x), round(y), round(width), LINE_HEIGHT), separator, p));
        fullText.append(token).append(separator);
        x += width + SPACE_WIDTH;
      }
      y += LINE_HEIGHT + LINE_GAP + PARAGRAPH_GAP;
    }
    return new OcrResult(fullText.toString().strip(), words);
  }

  private static double widthOf(String token) {
    double width = 0;
    for (int i = 0; i < token.length(); i++) {
      width += token.charAt(i) < 128 ? NARROW_CHAR_WIDTH : CHAR_WIDTH;
    }
    return width;
  }

  private static double round(double value) {
    return Math.round(value * 100_000.0) / 100_000.0;
  }
}
