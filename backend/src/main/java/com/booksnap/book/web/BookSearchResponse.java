package com.booksnap.book.web;

/**
 * 도서 검색 결과 한 건입니다.
 *
 * @param isbn         정리된 ISBN (ISBN-13 우선). 서재에 추가할 때 이 값을 그대로 보냅니다.
 * @param thumbnailUrl 표지 이미지 주소 (없으면 null)
 */
public record BookSearchResponse(
    String isbn, String title, String author, String thumbnailUrl, String publisher) {}
