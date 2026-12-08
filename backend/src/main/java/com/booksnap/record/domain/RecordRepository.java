package com.booksnap.record.domain;

import com.booksnap.book.domain.UserBook;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Record 엔티티에 대한 데이터베이스 접근 레포지토리입니다.
 *
 * <p>조회 쿼리는 항상 사용자 ID를 조건에 넣어, 다른 사람의 기록이 섞여 나오지 않게 합니다.
 * 응답에 책 정보가 함께 나가므로 userBook과 book을 fetch join으로 한 번에 가져옵니다. (N+1 방지)
 */
public interface RecordRepository extends JpaRepository<Record, Long> {

  /**
   * 특정 서재 도서에 대한 기록 목록을 생성일 내림차순으로 조회합니다.
   */
  List<Record> findAllByUserBookOrderByCreatedAtDesc(UserBook userBook);

  /**
   * 내 기록 한 건을 조회합니다. 다른 사용자의 기록이면 비어 있습니다.
   */
  @Query(
      "select r from Record r join fetch r.userBook ub join fetch ub.book "
          + "where r.id = :id and ub.user.id = :userId")
  Optional<Record> findOwned(@Param("id") Long id, @Param("userId") Long userId);

  /**
   * 도서별 피드: 특정 서재 도서의 기록을 최신순으로 조회합니다.
   */
  @Query(
      "select r from Record r join fetch r.userBook ub join fetch ub.book "
          + "where ub.id = :userBookId and ub.user.id = :userId "
          + "order by r.createdAt desc, r.id desc")
  Slice<Record> findFeedByUserBook(
      @Param("userBookId") Long userBookId, @Param("userId") Long userId, Pageable pageable);

  /**
   * 전체 피드: 내 모든 기록을 최신순으로 조회합니다.
   */
  @Query(
      "select r from Record r join fetch r.userBook ub join fetch ub.book "
          + "where ub.user.id = :userId "
          + "order by r.createdAt desc, r.id desc")
  Slice<Record> findFeedByUser(@Param("userId") Long userId, Pageable pageable);

  /**
   * 일간 조회: [from, to) 구간에 남긴 기록을 최신순으로 조회합니다.
   */
  @Query(
      "select r from Record r join fetch r.userBook ub join fetch ub.book "
          + "where ub.user.id = :userId and r.createdAt >= :from and r.createdAt < :to "
          + "order by r.createdAt desc, r.id desc")
  List<Record> findByUserBetween(
      @Param("userId") Long userId, @Param("from") Instant from, @Param("to") Instant to);

  /**
   * 월간 조회(캘린더 마커): [from, to) 구간에 남긴 기록의 생성 일시만 조회합니다.
   * 날짜별 집계는 사용자 시간대에 맞춰 애플리케이션에서 합니다.
   */
  @Query(
      "select r.createdAt from Record r "
          + "where r.userBook.user.id = :userId and r.createdAt >= :from and r.createdAt < :to")
  List<Instant> findCreatedAtByUserBetween(
      @Param("userId") Long userId, @Param("from") Instant from, @Param("to") Instant to);

  /**
   * 문장 검색: 추출한 문장에 검색어가 들어 있는 기록을 최신순으로 조회합니다.
   * pattern은 '!'를 이스케이프 문자로 쓰는 LIKE 패턴이어야 합니다.
   */
  @Query(
      "select r from Record r join fetch r.userBook ub join fetch ub.book "
          + "where ub.user.id = :userId and r.extractedText like :pattern escape '!' "
          + "order by r.createdAt desc, r.id desc")
  Slice<Record> search(@Param("userId") Long userId, @Param("pattern") String pattern, Pageable pageable);

  /**
   * 내 서재의 도서별 기록 수와 마지막 기록 일시를 한 번에 조회합니다.
   */
  @Query(
      "select new com.booksnap.record.domain.RecordStats(r.userBook.id, count(r), max(r.createdAt)) "
          + "from Record r where r.userBook.user.id = :userId group by r.userBook.id")
  List<RecordStats> summarizeByUser(@Param("userId") Long userId);

  /**
   * 서재 도서 한 권의 기록 수와 마지막 기록 일시를 조회합니다. 기록이 없으면 비어 있습니다.
   */
  @Query(
      "select new com.booksnap.record.domain.RecordStats(r.userBook.id, count(r), max(r.createdAt)) "
          + "from Record r where r.userBook.id = :userBookId group by r.userBook.id")
  Optional<RecordStats> summarizeByUserBook(@Param("userBookId") Long userBookId);

  /**
   * 사용자가 남긴 전체 기록 수를 셉니다.
   */
  @Query("select count(r) from Record r where r.userBook.user.id = :userId")
  long countByUser(@Param("userId") Long userId);

  /**
   * 서재 도서에 딸린 기록들의 사진 키를 조회합니다. (도서를 서재에서 지울 때 사진도 정리하기 위함)
   */
  @Query("select r.imageKey from Record r where r.userBook.id = :userBookId and r.imageKey is not null")
  List<String> findImageKeysByUserBook(@Param("userBookId") Long userBookId);

  /**
   * 해당 사진을 쓰는 기록이 있는지 확인합니다.
   */
  boolean existsByImageKey(String imageKey);

  /**
   * 서재 도서에 딸린 기록을 모두 삭제합니다.
   */
  @Modifying
  @Query("delete from Record r where r.userBook.id = :userBookId")
  int deleteAllByUserBook(@Param("userBookId") Long userBookId);
}
