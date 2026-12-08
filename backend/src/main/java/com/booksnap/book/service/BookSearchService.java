package com.booksnap.book.service;

import com.booksnap.book.domain.Isbn;
import com.booksnap.book.infrastructure.KakaoBookApiClient;
import com.booksnap.book.web.BookSearchResponse;
import com.booksnap.common.exception.ApiException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientException;

/**
 * 카카오 도서 검색 API를 통한 도서 검색을 담당하는 서비스 클래스입니다.
 */
@Service
public class BookSearchService {

  private final KakaoBookApiClient kakaoBookApiClient;

  public BookSearchService(KakaoBookApiClient kakaoBookApiClient) {
    this.kakaoBookApiClient = kakaoBookApiClient;
  }

  /**
   * 외부 API를 통해 도서를 검색합니다.
   */
  public List<BookSearchResponse> search(String query) {
    String keyword = query == null ? "" : query.trim();
    if (keyword.isEmpty()) {
      return List.of();
    }

    List<Map<String, Object>> documents;
    try {
      documents = kakaoBookApiClient.searchBooks(keyword);
    } catch (WebClientException e) {
      // 카카오 REST API 키가 없거나 틀린 경우(401), 할당량 초과, 네트워크 오류 등
      throw ApiException.badGateway("도서 검색 서비스에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.", e);
    }

    List<BookSearchResponse> results = new ArrayList<>();
    Set<String> seenIsbns = new HashSet<>();
    for (Map<String, Object> doc : documents) {
      String isbn = Isbn.normalizeOrNull(asString(doc.get("isbn")));
      String title = asString(doc.get("title"));
      // ISBN이 없는 결과는 서재에 담을 수 없으므로 건너뛰고, 같은 ISBN이 두 번 나오면 한 번만 보여줍니다.
      if (isbn == null || title == null || title.isBlank() || !seenIsbns.add(isbn)) {
        continue;
      }
      results.add(
          new BookSearchResponse(
              isbn,
              title,
              joinAuthors(doc.get("authors")),
              blankToNull(asString(doc.get("thumbnail"))),
              blankToNull(asString(doc.get("publisher")))));
    }
    return results;
  }

  private static String joinAuthors(Object authors) {
    if (authors instanceof List<?> list) {
      return list.stream()
          .filter(author -> author != null)
          .map(String::valueOf)
          .collect(Collectors.joining(", "));
    }
    return "";
  }

  private static String asString(Object value) {
    return value == null ? null : String.valueOf(value);
  }

  private static String blankToNull(String value) {
    return (value == null || value.isBlank()) ? null : value;
  }
}
