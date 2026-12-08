package com.booksnap.common.exception;

import org.springframework.http.HttpStatus;

/**
 * HTTP 상태 코드를 함께 실어 보내는 애플리케이션 예외입니다.
 * GlobalExceptionHandler가 상태 코드와 메시지를 그대로 에러 응답으로 바꿉니다.
 */
public class ApiException extends RuntimeException {

  private final HttpStatus status;

  public ApiException(HttpStatus status, String message) {
    super(message);
    this.status = status;
  }

  public ApiException(HttpStatus status, String message, Throwable cause) {
    super(message, cause);
    this.status = status;
  }

  public HttpStatus getStatus() {
    return status;
  }

  /** 400: 요청 값이 잘못된 경우 */
  public static ApiException badRequest(String message) {
    return new ApiException(HttpStatus.BAD_REQUEST, message);
  }

  /** 401: 토큰이 없거나 더 이상 유효하지 않은 경우 */
  public static ApiException unauthorized(String message) {
    return new ApiException(HttpStatus.UNAUTHORIZED, message);
  }

  /** 404: 대상이 없거나, 있어도 내 것이 아닌 경우 (존재 여부를 드러내지 않습니다) */
  public static ApiException notFound(String message) {
    return new ApiException(HttpStatus.NOT_FOUND, message);
  }

  /** 413: 업로드한 파일이 너무 큰 경우 */
  public static ApiException payloadTooLarge(String message) {
    return new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, message);
  }

  /** 415: 지원하지 않는 파일 형식인 경우 */
  public static ApiException unsupportedMediaType(String message) {
    return new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, message);
  }

  /** 502: 외부 서비스(카카오, Google Vision, S3) 호출이 실패한 경우 */
  public static ApiException badGateway(String message, Throwable cause) {
    return new ApiException(HttpStatus.BAD_GATEWAY, message, cause);
  }
}
