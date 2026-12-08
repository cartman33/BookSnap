import { Alert, Platform } from "react-native";

type ConfirmOptions = {
  confirmText?: string;
  cancelText?: string;
  /** 삭제처럼 되돌릴 수 없는 동작이면 true (iOS에서 빨간 글씨로 표시) */
  destructive?: boolean;
};

/**
 * 확인/취소를 묻고 결과를 Promise로 돌려줍니다.
 * react-native-web의 Alert.alert는 아무것도 띄우지 않으므로, 웹에서는 브라우저의 confirm을 씁니다.
 */
export function confirm(title: string, message?: string, options: ConfirmOptions = {}): Promise<boolean> {
  const { confirmText = "확인", cancelText = "취소", destructive = false } = options;

  if (Platform.OS === "web") {
    const text = message ? `${title}\n\n${message}` : title;
    return Promise.resolve(typeof window !== "undefined" && typeof window.confirm === "function" ? window.confirm(text) : true);
  }

  return new Promise((resolve) => {
    Alert.alert(
      title,
      message,
      [
        { text: cancelText, style: "cancel", onPress: () => resolve(false) },
        { text: confirmText, style: destructive ? "destructive" : "default", onPress: () => resolve(true) },
      ],
      { cancelable: true, onDismiss: () => resolve(false) },
    );
  });
}

/**
 * 확인 버튼 하나짜리 알림을 띄웁니다.
 */
export function notify(title: string, message?: string): void {
  if (Platform.OS === "web") {
    if (typeof window !== "undefined" && typeof window.alert === "function") {
      window.alert(message ? `${title}\n\n${message}` : title);
    }
    return;
  }
  Alert.alert(title, message);
}
