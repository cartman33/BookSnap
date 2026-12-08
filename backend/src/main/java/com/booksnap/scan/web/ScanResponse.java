package com.booksnap.scan.web;

import com.booksnap.ocr.OcrWord;
import java.util.List;

/**
 * 페이지 사진 업로드 + OCR 결과 응답입니다.
 *
 * @param imageKey 저장소 객체 키. 기록을 저장할 때 이 값을 그대로 다시 보냅니다.
 * @param imageUrl 사진을 내려받을 수 있는 URL (일정 시간 뒤 만료)
 * @param width    사진 가로 픽셀 수
 * @param height   사진 세로 픽셀 수
 * @param text     인식한 전체 텍스트
 * @param words    단어 목록. 좌표는 사진 크기 대비 비율(0~1)입니다.
 */
public record ScanResponse(
    String imageKey, String imageUrl, int width, int height, String text, List<OcrWord> words) {}
