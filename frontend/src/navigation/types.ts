import type { BottomTabScreenProps } from "@react-navigation/bottom-tabs";
import type { CompositeScreenProps, NavigatorScreenParams } from "@react-navigation/native";
import type { NativeStackScreenProps } from "@react-navigation/native-stack";

import type { RecordItem } from "../api/types";
import type { PreparedImage } from "../features/scan/prepareImage";

/** 하단 탭 */
export type TabParamList = {
  LibraryTab: undefined;
  CalendarTab: undefined;
  MyPageTab: undefined;
};

/** 탭 위에 쌓이는 화면들 */
export type RootStackParamList = {
  Main: NavigatorScreenParams<TabParamList> | undefined;
  BookSearch: undefined;
  /** 도서별 피드 */
  BookDetail: { userBookId: number; title: string };
  /** 페이지 촬영 */
  Capture: { userBookId: number; bookTitle: string };
  /** 사진 위에서 문장 고르기 */
  SentencePicker: { userBookId: number; bookTitle: string; photo: PreparedImage };
  /** 기록 수정 */
  RecordEdit: { record: RecordItem };
  /** 문장 검색 */
  RecordSearch: undefined;
};

export type RootStackScreenProps<T extends keyof RootStackParamList> = NativeStackScreenProps<RootStackParamList, T>;

export type TabScreenProps<T extends keyof TabParamList> = CompositeScreenProps<
  BottomTabScreenProps<TabParamList, T>,
  NativeStackScreenProps<RootStackParamList>
>;

declare global {
  namespace ReactNavigation {
    // useNavigation()이 화면 이름과 파라미터를 알 수 있게 합니다.
    interface RootParamList extends RootStackParamList {}
  }
}
