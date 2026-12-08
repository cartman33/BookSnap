package com.booksnap.ocr;

import com.booksnap.image.PageImage;

/**
 * 사진에서 글자와 그 위치를 읽어내는 OCR 클라이언트입니다.
 *
 * <p>구현은 두 가지입니다. {@code booksnap.ocr.provider} 설정으로 고릅니다.
 * <ul>
 *   <li>{@code google}: Google Cloud Vision API</li>
 *   <li>{@code mock}: 예시 문장을 돌려주는 개발용 구현 (API 키 없이 화면 흐름을 확인할 때 쓰는 기본값)</li>
 * </ul>
 */
public interface OcrClient {

  /**
   * 이미지의 글자를 인식합니다. 글자가 없으면 빈 결과를 반환합니다.
   *
   * @throws OcrException OCR 서비스 호출에 실패한 경우
   */
  OcrResult recognize(PageImage image);
}
