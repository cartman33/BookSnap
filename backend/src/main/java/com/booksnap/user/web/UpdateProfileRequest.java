package com.booksnap.user.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 프로필(닉네임) 수정 요청입니다.
 */
public record UpdateProfileRequest(@NotBlank @Size(max = 100) String nickname) {}
