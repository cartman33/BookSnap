package com.booksnap.book.domain;

import com.booksnap.user.domain.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * UserBook 엔티티에 대한 데이터베이스 접근 레포지토리입니다.
 */
public interface UserBookRepository extends JpaRepository<UserBook, Long> {

  /**
   * 특정 사용자의 서재 목록을 조회합니다.
   */
  List<UserBook> findAllByUser(User user);

  /**
   * 특정 사용자가 특정 책을 이미 서재에 등록했는지 확인합니다.
   */
  Optional<UserBook> findByUserAndBook(User user, Book book);

  /**
   * 사용자의 서재 목록을 도서 정보와 함께 한 번에 조회합니다. (N+1 방지)
   */
  @Query("select ub from UserBook ub join fetch ub.book where ub.user.id = :userId")
  List<UserBook> findAllWithBookByUserId(@Param("userId") Long userId);

  /**
   * 내 서재의 도서 한 권을 도서 정보와 함께 조회합니다. 다른 사용자의 서재 도서면 비어 있습니다.
   */
  @Query("select ub from UserBook ub join fetch ub.book where ub.id = :id and ub.user.id = :userId")
  Optional<UserBook> findOwned(@Param("id") Long id, @Param("userId") Long userId);

  /**
   * 사용자가 해당 ISBN의 책을 이미 서재에 등록했는지 확인합니다. (user.id, book.isbn 기준)
   */
  boolean existsByUserIdAndBookIsbn(Long userId, String isbn);

  /**
   * 사용자의 서재에 있는 도서 수를 셉니다.
   */
  long countByUserId(Long userId);

  /**
   * 사용자의 서재에서 해당 상태(읽는 중/완독)인 도서 수를 셉니다.
   */
  long countByUserIdAndStatus(Long userId, BookStatus status);
}
