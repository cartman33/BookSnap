package com.booksnap.book.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 내 서재에 책을 추가하는 요청입니다. 검색 결과로 받은 값을 그대로 보냅니다.
 * 저자·표지 주소·출판사가 컬럼 길이보다 길면 거부하지 않고 잘라서 저장합니다.
 */
public record AddBookRequest(
    @NotBlank @Size(max = 40) String isbn,
    @NotBlank String title,
    String author,
    String thumbnailUrl,
    String publisher) {}
