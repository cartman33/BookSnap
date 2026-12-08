package com.booksnap.ocr;

import java.util.List;

/**
 * 사진 한 장에 대한 OCR 결과입니다.
 *
 * @param text  인식한 전체 텍스트
 * @param words 단어 목록 (읽는 순서, 좌표 포함)
 */
public record OcrResult(String text, List<OcrWord> words) {

  public OcrResult {
    text = text == null ? "" : text;
    words = words == null ? List.of() : List.copyOf(words);
  }

  /** 글자를 하나도 찾지 못한 결과 */
  public static OcrResult empty() {
    return new OcrResult("", List.of());
  }
}
