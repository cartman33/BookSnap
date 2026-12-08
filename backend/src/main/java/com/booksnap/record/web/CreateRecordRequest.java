package com.booksnap.record.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 독서 기록 생성 요청입니다.
 *
 * @param userBookId    기록을 남길 서재 도서 ID
 * @param pageNumber    책의 페이지 번호 (모르면 비워 둘 수 있습니다)
 * @param imageKey      POST /api/scans 응답으로 받은 사진 키
 * @param extractedText 사용자가 최종 선택(또는 직접 입력)한 문장
 */
public record CreateRecordRequest(
    @NotNull Long userBookId,
    @Min(1) @Max(99999) Integer pageNumber,
    @Size(max = 500) String imageKey,
    @NotBlank @Size(max = 5000) String extractedText) {}
