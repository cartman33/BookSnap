package com.booksnap.common.web;

import com.booksnap.common.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * 애플리케이션 전역에서 발생하는 예외를 처리하여 표준화된 에러 응답을 반환합니다.
 * 모든 에러 응답의 본문은 {"message": "..."} 형태입니다.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  /**
   * API 에러 응답을 위한 레코드입니다.
   */
  public record ApiError(String message) {}

  /**
   * 상태 코드를 직접 지정한 애플리케이션 예외(ApiException)를 처리합니다.
   */
  @ExceptionHandler(ApiException.class)
  public ResponseEntity<ApiError> handleApiException(ApiException e) {
    if (e.getStatus().is5xxServerError()) {
      // 외부 서비스 장애 등은 원인을 로그로 남겨 둡니다.
      log.warn("API error {}: {}", e.getStatus().value(), e.getMessage(), e);
    }
    return ResponseEntity.status(e.getStatus()).body(new ApiError(e.getMessage()));
  }

  /**
   * 잘못된 인자 값이 전달된 경우(IllegalArgumentException)를 처리합니다.
   */
  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<ApiError> handleIllegalArgument(IllegalArgumentException e) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiError(e.getMessage()));
  }

  /**
   * @Valid 검증에 실패한 경우를 처리합니다.
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException e) {
    // 첫 번째 검증 에러 메시지를 가져오거나 기본 메시지를 반환합니다.
    String msg =
        e.getBindingResult().getFieldErrors().stream()
            .findFirst()
            .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
            .orElse("요청 값이 올바르지 않습니다.");
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiError(msg));
  }

  /**
   * 파라미터 타입이 맞지 않거나(예: 숫자 자리에 문자) 본문 JSON을 읽을 수 없는 경우를 처리합니다.
   */
  @ExceptionHandler({MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
  public ResponseEntity<ApiError> handleUnreadableRequest(Exception e) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiError("요청 값이 올바르지 않습니다."));
  }

  /**
   * 업로드한 파일이 서버 허용 크기(spring.servlet.multipart.*)를 넘은 경우를 처리합니다.
   */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<ApiError> handleMaxUploadSize(MaxUploadSizeExceededException e) {
    return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
        .body(new ApiError("사진 용량이 너무 큽니다. 더 작은 사진으로 다시 시도해 주세요."));
  }

  /**
   * 위에서 처리하지 못한 나머지 예외를 처리합니다.
   * 스프링 MVC 표준 예외(없는 주소 404, 허용되지 않은 메서드 405, 필수 파라미터 누락 400 등)는
   * 원래 상태 코드를 유지하고, 그 밖의 예외는 500으로 응답하면서 로그를 남깁니다.
   */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiError> handleUnexpected(Exception e) {
    if (e instanceof ErrorResponse errorResponse) {
      HttpStatusCode status = errorResponse.getStatusCode();
      String msg = status.value() == HttpStatus.NOT_FOUND.value()
          ? "요청한 주소를 찾을 수 없습니다."
          : "요청을 처리할 수 없습니다.";
      return ResponseEntity.status(status).body(new ApiError(msg));
    }
    log.error("Unhandled exception", e);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(new ApiError("서버에서 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."));
  }
}
