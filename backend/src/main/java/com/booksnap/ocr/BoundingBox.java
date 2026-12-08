package com.booksnap.ocr;

/**
 * 사진 위에서 글자가 차지하는 사각형 영역입니다.
 *
 * <p>모든 값은 이미지 크기에 대한 비율(0~1)입니다. x·width는 이미지 가로, y·height는 이미지 세로 기준이며
 * 원점은 왼쪽 위입니다. 앱은 화면에 그린 사진 크기를 곱하기만 하면 되므로, 사진을 어떤 크기로 보여주든 좌표가 맞습니다.
 */
public record BoundingBox(double x, double y, double width, double height) {}
