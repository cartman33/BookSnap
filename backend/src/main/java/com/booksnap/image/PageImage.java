package com.booksnap.image;

import com.booksnap.common.exception.ApiException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

/**
 * 업로드된 책 페이지 사진 한 장입니다. 형식과 픽셀 크기를 함께 들고 다닙니다.
 *
 * @param bytes  원본 파일 내용
 * @param type   이미지 형식 (JPEG/PNG)
 * @param width  가로 픽셀 수
 * @param height 세로 픽셀 수
 */
public record PageImage(byte[] bytes, ImageType type, int width, int height) {

  /** 한 변의 최대 픽셀 수. 이보다 큰 이미지는 받지 않습니다. */
  private static final int MAX_DIMENSION = 12_000;

  /**
   * 파일 내용을 검사해 PageImage를 만듭니다.
   * 픽셀 전체를 디코딩하지 않고 헤더만 읽어 크기를 알아냅니다.
   *
   * @throws ApiException JPEG/PNG가 아니면 415, 손상됐거나 크기를 읽을 수 없으면 400
   */
  public static PageImage read(byte[] bytes) {
    ImageType type =
        ImageType.detect(bytes)
            .orElseThrow(() -> ApiException.unsupportedMediaType("JPEG 또는 PNG 사진만 올릴 수 있습니다."));

    try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
      Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
      if (!readers.hasNext()) {
        throw ApiException.badRequest("사진을 읽을 수 없습니다. 다시 촬영해 주세요.");
      }
      ImageReader reader = readers.next();
      try {
        reader.setInput(in, true, true);
        int width = reader.getWidth(0);
        int height = reader.getHeight(0);
        if (width <= 0 || height <= 0 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
          throw ApiException.badRequest("사진 크기가 올바르지 않습니다.");
        }
        return new PageImage(bytes, type, width, height);
      } finally {
        reader.dispose();
      }
    } catch (IOException | RuntimeException e) {
      if (e instanceof ApiException apiException) {
        throw apiException;
      }
      // ImageIO는 손상된 파일에서 IOException 외에 IllegalArgumentException 등도 던질 수 있습니다.
      throw ApiException.badRequest("사진을 읽을 수 없습니다. 다시 촬영해 주세요.");
    }
  }
}
