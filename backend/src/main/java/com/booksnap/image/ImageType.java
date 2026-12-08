package com.booksnap.image;

import java.util.Optional;

/**
 * 업로드를 허용하는 이미지 형식입니다.
 * 클라이언트가 보낸 Content-Type은 믿지 않고, 파일 앞부분의 시그니처(매직 넘버)로 판별합니다.
 */
public enum ImageType {
  JPEG("image/jpeg", "jpg"),
  PNG("image/png", "png");

  private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

  private final String mimeType;
  private final String extension;

  ImageType(String mimeType, String extension) {
    this.mimeType = mimeType;
    this.extension = extension;
  }

  public String mimeType() {
    return mimeType;
  }

  public String extension() {
    return extension;
  }

  /**
   * 파일 내용으로 이미지 형식을 판별합니다. JPEG/PNG가 아니면 빈 Optional을 반환합니다.
   */
  public static Optional<ImageType> detect(byte[] content) {
    if (content == null) {
      return Optional.empty();
    }
    if (content.length >= 3
        && (content[0] & 0xFF) == 0xFF
        && (content[1] & 0xFF) == 0xD8
        && (content[2] & 0xFF) == 0xFF) {
      return Optional.of(JPEG);
    }
    if (content.length >= PNG_SIGNATURE.length) {
      boolean png = true;
      for (int i = 0; i < PNG_SIGNATURE.length; i++) {
        if (content[i] != PNG_SIGNATURE[i]) {
          png = false;
          break;
        }
      }
      if (png) {
        return Optional.of(PNG);
      }
    }
    return Optional.empty();
  }

  /**
   * 파일 확장자(jpg, png)로 이미지 형식을 찾습니다.
   */
  public static Optional<ImageType> fromExtension(String extension) {
    for (ImageType type : values()) {
      if (type.extension.equalsIgnoreCase(extension)) {
        return Optional.of(type);
      }
    }
    return Optional.empty();
  }
}
