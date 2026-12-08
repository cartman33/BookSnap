package com.booksnap.book.web;

import com.booksnap.book.domain.BookStatus;
import jakarta.validation.constraints.NotNull;

/**
 * 서재 도서의 읽기 상태(READING, COMPLETED) 변경 요청입니다.
 */
public record UpdateBookStatusRequest(@NotNull BookStatus status) {}
