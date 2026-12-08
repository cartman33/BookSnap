package com.booksnap.user.web;

import com.booksnap.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 내 정보(마이페이지) API를 제공하는 컨트롤러입니다.
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

  private final UserService userService;

  public UserController(UserService userService) {
    this.userService = userService;
  }

  /**
   * 내 정보와 독서 통계를 조회합니다. 앱을 다시 켰을 때 저장해 둔 토큰이 아직 유효한지 확인하는 데에도 씁니다.
   */
  @GetMapping("/me")
  public ResponseEntity<MeResponse> me(@AuthenticationPrincipal Long userId) {
    return ResponseEntity.ok(userService.me(userId));
  }

  /**
   * 닉네임을 변경합니다.
   */
  @PatchMapping("/me")
  public ResponseEntity<MeResponse> updateProfile(
      @AuthenticationPrincipal Long userId, @Valid @RequestBody UpdateProfileRequest req) {
    return ResponseEntity.ok(userService.updateNickname(userId, req.nickname()));
  }
}
