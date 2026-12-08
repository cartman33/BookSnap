/**
 * 앱 전체에서 쓰는 색과 글꼴입니다.
 * SRS의 UI 콘셉트(아이보리/웜그레이 배경, 진한 글자, 명조체 포인트)를 한곳에 모았습니다.
 */
export const colors = {
  /** 화면 배경 (아이보리) */
  background: "#FAF7F2",
  /** 카드, 입력창 배경 */
  surface: "#FFFFFF",
  /** 옅은 구분선, 배지 배경 */
  border: "#E8E2D6",
  /** 포인트 색 (웜그레이) */
  primary: "#8E806A",
  primaryDark: "#6F6352",
  text: "#1F1F1F",
  textSecondary: "#666666",
  textMuted: "#999999",
  danger: "#B00020",
  /** 사진 위에서 고른 단어를 칠하는 형광펜 색 */
  highlight: "rgba(255, 196, 0, 0.42)",
  /** 사진 위에서 아직 고르지 않은 단어 */
  wordIdle: "rgba(142, 128, 106, 0.16)",
} as const;

/**
 * 글꼴 이름. App.tsx에서 expo-font로 불러옵니다.
 * 책에서 옮겨 온 문장과 앱 이름처럼 "읽는 글"에만 명조체를 씁니다.
 */
export const fonts = {
  serif: "NanumMyeongjo_400Regular",
} as const;

/** 카드에 쓰는 옅은 그림자 (iOS: shadow*, Android: elevation) */
export const cardShadow = {
  shadowColor: "#000",
  shadowOffset: { width: 0, height: 1 },
  shadowOpacity: 0.08,
  shadowRadius: 3,
  elevation: 2,
} as const;
