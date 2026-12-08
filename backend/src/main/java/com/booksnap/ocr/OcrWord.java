package com.booksnap.ocr;

/**
 * OCR로 인식한 단어 하나입니다. 읽는 순서대로 나열됩니다.
 *
 * @param text      단어 문자열
 * @param box       사진 위 위치 (이미지 크기 대비 비율)
 * @param separator 이 단어 뒤에 이어 붙일 문자열. "" (바로 붙임), " " (띄어쓰기·줄바꿈), "\n" (문단 끝) 중 하나
 * @param paragraph 이 단어가 속한 문단 번호 (0부터). 앱이 문장 단위로 묶을 때 문단 경계를 넘지 않도록 씁니다.
 */
public record OcrWord(String text, BoundingBox box, String separator, int paragraph) {

  public static final String JOIN = "";
  public static final String SPACE = " ";
  public static final String PARAGRAPH_BREAK = "\n";
}
