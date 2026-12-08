import { Platform } from "react-native";
import * as SecureStore from "expo-secure-store";

import type { Tokens } from "../api/types";

const STORAGE_KEY = "booksnap.tokens";

/**
 * 로그인 토큰을 기기에 보관합니다. 앱을 다시 켜도 로그인이 유지되게 하기 위함입니다.
 * - iOS/Android: expo-secure-store (Keychain / Keystore로 암호화 저장)
 * - 웹: SecureStore를 쓸 수 없어 localStorage에 저장 (개발 확인용)
 */

function webStorage(): Storage | null {
  try {
    return typeof localStorage === "undefined" ? null : localStorage;
  } catch {
    return null; // 사생활 보호 모드 등에서 접근이 막힌 경우
  }
}

export async function loadTokens(): Promise<Tokens | null> {
  try {
    const raw =
      Platform.OS === "web"
        ? (webStorage()?.getItem(STORAGE_KEY) ?? null)
        : await SecureStore.getItemAsync(STORAGE_KEY);
    if (!raw) return null;

    const parsed: unknown = JSON.parse(raw);
    if (
      typeof parsed === "object" &&
      parsed !== null &&
      typeof (parsed as Tokens).accessToken === "string" &&
      typeof (parsed as Tokens).refreshToken === "string"
    ) {
      return parsed as Tokens;
    }
    return null;
  } catch {
    // 저장소를 읽지 못하면 로그아웃 상태로 시작합니다.
    return null;
  }
}

export async function saveTokens(tokens: Tokens): Promise<void> {
  const raw = JSON.stringify({ accessToken: tokens.accessToken, refreshToken: tokens.refreshToken });
  try {
    if (Platform.OS === "web") {
      webStorage()?.setItem(STORAGE_KEY, raw);
    } else {
      await SecureStore.setItemAsync(STORAGE_KEY, raw);
    }
  } catch {
    // 저장에 실패해도 이번 실행 동안은 메모리의 토큰으로 계속 쓸 수 있습니다.
  }
}

export async function clearTokens(): Promise<void> {
  try {
    if (Platform.OS === "web") {
      webStorage()?.removeItem(STORAGE_KEY);
    } else {
      await SecureStore.deleteItemAsync(STORAGE_KEY);
    }
  } catch {
    // 무시: 다음 실행 때 토큰이 남아 있어도 서버가 만료 여부를 판단합니다.
  }
}
