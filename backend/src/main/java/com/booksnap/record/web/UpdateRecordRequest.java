package com.booksnap.record.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 독서 기록 수정 요청입니다. 두 값 모두 보낸 값으로 덮어씁니다. (pageNumber를 비우면 페이지 번호가 지워집니다.)
 */
public record UpdateRecordRequest(
    @Min(1) @Max(99999) Integer pageNumber,
    @NotBlank @Size(max = 5000) String extractedText) {}
