import { ImageManipulator, SaveFormat } from "expo-image-manipulator";

/** 업로드할 준비가 끝난 사진 */
export type PreparedImage = {
  /** 기기에 저장된 JPEG 파일 주소 */
  uri: string;
  width: number;
  height: number;
};

/** 긴 변의 최대 픽셀 수. 책 한 쪽의 글자를 인식하기에 충분하면서 업로드가 가벼운 크기입니다. */
const MAX_LONG_EDGE = 2000;
const JPEG_QUALITY = 0.8;

/**
 * 촬영했거나 앨범에서 고른 사진을 업로드용으로 다듬습니다.
 *
 * 1. 회전 정보(EXIF) 반영: 휴대폰 사진은 "옆으로 누운 픽셀 + 돌려서 보라는 표시"로 저장되는 경우가 많습니다.
 *    이 표시를 실제 픽셀에 반영해 두어야 서버의 OCR 좌표와 화면에 보이는 사진의 방향이 어긋나지 않습니다.
 * 2. 크기 줄이기: 1,200만 화소 원본(수 MB)을 그대로 올리면 느리고 OCR 요청 한도에도 걸립니다.
 * 3. JPEG로 통일: 아이폰의 HEIC 등 서버가 받지 않는 형식을 걸러 냅니다.
 */
export async function prepareImage(uri: string): Promise<PreparedImage> {
  const context = ImageManipulator.manipulate(uri);
  try {
    // 이미지를 불러오는 시점에 회전이 반영되므로, 여기서 얻는 크기가 화면에 보이는 방향 기준입니다.
    let image = await context.renderAsync();

    const longEdge = Math.max(image.width, image.height);
    if (longEdge > MAX_LONG_EDGE) {
      const scale = MAX_LONG_EDGE / longEdge;
      const resized = await context
        .resize({ width: Math.round(image.width * scale), height: Math.round(image.height * scale) })
        .renderAsync();
      image.release();
      image = resized;
    }

    const saved = await image.saveAsync({ format: SaveFormat.JPEG, compress: JPEG_QUALITY });
    image.release();
    return { uri: saved.uri, width: saved.width, height: saved.height };
  } finally {
    context.release();
  }
}
