import { Platform } from "react-native";

import { api } from "./client";
import type { ScanResult } from "./types";

/** OCR까지 기다려야 하므로 일반 요청보다 제한 시간을 넉넉하게 둡니다. */
const SCAN_TIMEOUT_MS = 60_000;

/**
 * 페이지 사진을 올리고 OCR 결과(글자와 좌표)를 받습니다.
 *
 * @param uri 기기에 저장된 JPEG 파일 주소 (prepareImage를 거친 것)
 */
export async function uploadScan(uri: string): Promise<ScanResult> {
  const form = new FormData();
  if (Platform.OS === "web") {
    // 웹에서는 파일 주소(blob:)를 실제 Blob으로 바꿔서 넣어야 합니다.
    const blob = await (await fetch(uri)).blob();
    form.append("image", blob, "page.jpg");
  } else {
    // React Native의 FormData는 { uri, name, type } 객체를 파일로 취급합니다.
    form.append("image", { uri, name: "page.jpg", type: "image/jpeg" } as unknown as Blob);
  }

  const { data } = await api.post<ScanResult>("/api/scans", form, {
    headers: { "Content-Type": "multipart/form-data" },
    timeout: SCAN_TIMEOUT_MS,
  });
  return data;
}

/**
 * 기록으로 저장하지 않고 화면을 떠날 때, 올려 둔 사진을 서버에서 지웁니다.
 */
export async function discardScan(imageKey: string): Promise<void> {
  await api.delete("/api/scans", { params: { imageKey } });
}
