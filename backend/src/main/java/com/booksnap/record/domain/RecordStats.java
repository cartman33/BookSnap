package com.booksnap.record.domain;

import java.time.Instant;

/**
 * 서재 도서 한 권에 쌓인 기록의 요약입니다. (JPQL 생성자 표현식으로 조회합니다.)
 *
 * @param userBookId   서재 도서 ID
 * @param recordCount  기록 수
 * @param lastRecordAt 가장 최근 기록 일시
 */
public record RecordStats(Long userBookId, Long recordCount, Instant lastRecordAt) {}
