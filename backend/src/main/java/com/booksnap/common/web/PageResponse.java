package com.booksnap.common.web;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Slice;

/**
 * 무한 스크롤용 목록 응답입니다.
 * 전체 개수는 세지 않고, 다음 페이지가 있는지만 알려줍니다.
 */
public record PageResponse<T>(List<T> items, int page, int size, boolean hasNext) {

  public static <S, T> PageResponse<T> from(Slice<S> slice, Function<? super S, ? extends T> mapper) {
    List<T> items = slice.getContent().stream().<T>map(mapper).toList();
    return new PageResponse<>(items, slice.getNumber(), slice.getSize(), slice.hasNext());
  }
}
