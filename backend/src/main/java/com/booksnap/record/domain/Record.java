package com.booksnap.record.domain;

import com.booksnap.book.domain.UserBook;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사용자가 책에서 추출한 문장과 사진 정보를 담는 엔티티 클래스입니다.
 * 특정 UserBook(내 서재의 책)에 종속됩니다.
 */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "records")
public class Record {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "user_book_id", nullable = false)
  private UserBook userBook;     // 연결된 서재 도서

  @Column(name = "page_number")
  private Integer pageNumber;    // 책의 페이지 번호

  /**
   * 원본 페이지 사진의 저장소 객체 키입니다. (예: users/1/2026/12/0f3c....jpg)
   *
   * <p>SRS 스키마의 image_url 컬럼을 그대로 쓰지만, 전체 URL이 아니라 키만 저장합니다.
   * S3 버킷을 비공개로 두고 조회할 때마다 만료 시간이 있는 URL을 새로 만들어 주기 때문입니다.
   */
  @Column(name = "image_url", length = 500)
  private String imageKey;

  @Lob
  @Column(name = "extracted_text", columnDefinition = "TEXT")
  private String extractedText;  // OCR로 추출하여 사용자가 선택한 문장

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;     // 기록 생성 일시

  public Record(UserBook userBook, Integer pageNumber, String imageKey, String extractedText) {
    this.userBook = userBook;
    this.pageNumber = pageNumber;
    this.imageKey = imageKey;
    this.extractedText = extractedText;
  }

  @PrePersist
  void prePersist() {
    if (createdAt == null) {
      createdAt = Instant.now();
    }
  }

  /**
   * 페이지 번호와 문장을 수정합니다. 사진과 생성 일시는 바뀌지 않습니다.
   */
  public void update(Integer pageNumber, String extractedText) {
    this.pageNumber = pageNumber;
    this.extractedText = extractedText;
  }
}
