package com.booksnap.image;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.booksnap.common.exception.ApiException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class PageImageTest {

  static byte[] encode(String format, int width, int height) throws IOException {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    assertTrue(ImageIO.write(image, format, out));
    return out.toByteArray();
  }

  @Test
  @DisplayName("파일 내용의 시그니처로 JPEG와 PNG를 구분한다")
  void detectsTypeFromContent() throws IOException {
    assertEquals(Optional.of(ImageType.JPEG), ImageType.detect(encode("jpg", 8, 8)));
    assertEquals(Optional.of(ImageType.PNG), ImageType.detect(encode("png", 8, 8)));
    assertEquals(Optional.empty(), ImageType.detect("GIF89a....".getBytes(StandardCharsets.US_ASCII)));
    assertEquals(Optional.empty(), ImageType.detect(new byte[0]));
    assertEquals(Optional.empty(), ImageType.detect(null));
  }

  @Test
  @DisplayName("헤더만 읽어 가로·세로 픽셀 수를 알아낸다")
  void readsDimensions() throws IOException {
    PageImage jpeg = PageImage.read(encode("jpg", 300, 420));
    assertEquals(ImageType.JPEG, jpeg.type());
    assertEquals(300, jpeg.width());
    assertEquals(420, jpeg.height());

    PageImage png = PageImage.read(encode("png", 64, 32));
    assertEquals(ImageType.PNG, png.type());
    assertEquals(64, png.width());
    assertEquals(32, png.height());
  }

  @Test
  @DisplayName("JPEG/PNG가 아닌 파일은 415로 거부한다")
  void rejectsUnsupportedFormats() {
    byte[] gif = "GIF89a-not-really-a-gif".getBytes(StandardCharsets.US_ASCII);

    ApiException e = assertThrows(ApiException.class, () -> PageImage.read(gif));
    assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, e.getStatus());
  }

  @Test
  @DisplayName("시그니처만 JPEG이고 내용이 깨진 파일은 400으로 거부한다")
  void rejectsCorruptedImages() {
    byte[] broken = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x01, 0x02, 0x03};

    ApiException e = assertThrows(ApiException.class, () -> PageImage.read(broken));
    assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
  }
}
