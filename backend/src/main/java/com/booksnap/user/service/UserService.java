package com.booksnap.user.service;

import com.booksnap.book.domain.BookStatus;
import com.booksnap.book.domain.UserBookRepository;
import com.booksnap.common.exception.ApiException;
import com.booksnap.record.domain.RecordRepository;
import com.booksnap.user.domain.User;
import com.booksnap.user.domain.UserRepository;
import com.booksnap.user.web.MeResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 내 정보 조회와 프로필 수정을 담당하는 서비스입니다.
 */
@Service
public class UserService {

  private final UserRepository userRepository;
  private final UserBookRepository userBookRepository;
  private final RecordRepository recordRepository;

  public UserService(
      UserRepository userRepository,
      UserBookRepository userBookRepository,
      RecordRepository recordRepository) {
    this.userRepository = userRepository;
    this.userBookRepository = userBookRepository;
    this.recordRepository = recordRepository;
  }

  /**
   * 내 정보와 독서 통계를 조회합니다.
   */
  @Transactional(readOnly = true)
  public MeResponse me(Long userId) {
    return toResponse(findUser(userId));
  }

  /**
   * 닉네임을 변경합니다.
   */
  @Transactional
  public MeResponse updateNickname(Long userId, String nickname) {
    User user = findUser(userId);
    user.updateNickname(nickname.trim());
    return toResponse(user);
  }

  private User findUser(Long userId) {
    // 토큰은 유효하지만 사용자가 삭제된 경우: 앱이 로그인 화면으로 돌아가도록 401로 응답합니다.
    return userRepository
        .findById(userId)
        .orElseThrow(() -> ApiException.unauthorized("사용자를 찾을 수 없습니다."));
  }

  private MeResponse toResponse(User user) {
    Long userId = user.getId();
    MeResponse.Stats stats =
        new MeResponse.Stats(
            userBookRepository.countByUserId(userId),
            userBookRepository.countByUserIdAndStatus(userId, BookStatus.COMPLETED),
            recordRepository.countByUser(userId));
    return new MeResponse(user.getId(), user.getEmail(), user.getNickname(), user.getCreatedAt(), stats);
  }
}
