package com.booksnap.ocr;

/**
 * OCR 서비스 호출이 실패했을 때 던지는 예외입니다.
 */
public class OcrException extends RuntimeException {

  public OcrException(String message) {
    super(message);
  }

  public OcrException(String message, Throwable cause) {
    super(message, cause);
  }
}
