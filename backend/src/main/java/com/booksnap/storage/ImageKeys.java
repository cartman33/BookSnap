package com.booksnap.storage;

import com.booksnap.image.ImageType;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 저장소 객체 키를 만들고 검증합니다.
 *
 * <p>키 형식: {@code users/{userId}/{yyyy}/{MM}/{uuid}.{jpg|png}}
 *
 * <p>키에 사용자 ID가 들어 있으므로, 클라이언트가 보낸 키가 정말 그 사용자의 것인지 문자열만으로 확인할 수 있습니다.
 * 형식을 정규식으로 고정해 두어 {@code ../} 같은 경로 조작도 통과하지 못합니다.
 */
public final class ImageKeys {

  private static final Pattern KEY_PATTERN =
      Pattern.compile("^users/([1-9][0-9]{0,18})/[0-9]{4}/[0-9]{2}/[0-9a-f]{32}\\.(jpg|png)$");

  private ImageKeys() {}

  /**
   * 새 이미지에 쓸 키를 만듭니다.
   */
  public static String generate(Long userId, ImageType type, LocalDate date) {
    String uuid = UUID.randomUUID().toString().replace("-", "");
    return String.format(
        "users/%d/%04d/%02d/%s.%s",
        userId, date.getYear(), date.getMonthValue(), uuid, type.extension());
  }

  /**
   * 키가 정해진 형식을 따르는지 확인합니다.
   */
  public static boolean isValid(String key) {
    return key != null && KEY_PATTERN.matcher(key).matches();
  }

  /**
   * 키가 형식에 맞고, 해당 사용자의 이미지인지 확인합니다.
   */
  public static boolean isOwnedBy(String key, Long userId) {
    if (key == null || userId == null) {
      return false;
    }
    Matcher matcher = KEY_PATTERN.matcher(key);
    return matcher.matches() && matcher.group(1).equals(String.valueOf(userId));
  }

  /**
   * 키의 확장자로 이미지 형식을 알아냅니다.
   */
  public static Optional<ImageType> typeOf(String key) {
    if (!isValid(key)) {
      return Optional.empty();
    }
    return ImageType.fromExtension(key.substring(key.lastIndexOf('.') + 1));
  }
}
