package com.booksnap.ocr.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.booksnap.image.ImageType;
import com.booksnap.image.PageImage;
import com.booksnap.ocr.BoundingBox;
import com.booksnap.ocr.OcrResult;
import com.booksnap.ocr.OcrWord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MockOcrClientTest {

  private final MockOcrClient client = new MockOcrClient();
  private final PageImage anyImage = new PageImage(new byte[] {1, 2, 3}, ImageType.JPEG, 1200, 1600);

  @Test
  @DisplayName("예시 문장을 페이지 안쪽에 배치해서 돌려준다")
  void laysOutSampleTextInsideThePage() {
    OcrResult result = client.recognize(anyImage);

    assertFalse(result.words().isEmpty());
    assertTrue(result.text().startsWith("[예시]"), "가짜 결과라는 것을 문장에서 알 수 있어야 한다");
    for (OcrWord word : result.words()) {
      BoundingBox box = word.box();
      assertFalse(word.text().isBlank());
      assertTrue(box.x() >= 0 && box.y() >= 0);
      assertTrue(box.x() + box.width() <= 1.0, "오른쪽 여백을 넘지 않는다: " + word.text());
      assertTrue(box.y() + box.height() <= 1.0, "아래쪽 여백을 넘지 않는다: " + word.text());
    }
  }

  @Test
  @DisplayName("문단마다 번호를 매기고, 문단의 마지막 단어는 문단 끝으로 표시한다")
  void marksParagraphs() {
    OcrResult result = client.recognize(anyImage);

    int lastParagraph = result.words().get(result.words().size() - 1).paragraph();
    assertEquals(MockOcrClient.PARAGRAPHS.size() - 1, lastParagraph);

    for (int i = 0; i < result.words().size(); i++) {
      OcrWord word = result.words().get(i);
      boolean lastOfParagraph =
          i == result.words().size() - 1 || result.words().get(i + 1).paragraph() != word.paragraph();
      assertEquals(lastOfParagraph ? OcrWord.PARAGRAPH_BREAK : OcrWord.SPACE, word.separator());
    }
  }

  @Test
  @DisplayName("같은 줄의 단어끼리는 겹치지 않는다")
  void wordsOnTheSameLineDoNotOverlap() {
    OcrResult result = client.recognize(anyImage);

    for (int i = 1; i < result.words().size(); i++) {
      BoundingBox previous = result.words().get(i - 1).box();
      BoundingBox current = result.words().get(i).box();
      if (Math.abs(previous.y() - current.y()) < 1e-9) {
        assertTrue(current.x() >= previous.x() + previous.width(), "단어가 앞 단어와 겹친다: index " + i);
      } else {
        assertTrue(current.y() > previous.y(), "다음 줄은 아래에 있어야 한다: index " + i);
      }
    }
  }
}
