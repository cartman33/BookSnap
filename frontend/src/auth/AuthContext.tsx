import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import axios from "axios";

import * as authApi from "../api/auth";
import { onSessionExpired, setSession } from "../api/client";
import type { Me, Tokens } from "../api/types";
import { clearTokens, loadTokens, saveTokens } from "./tokenStorage";

type AuthStatus = "loading" | "signedOut" | "signedIn";

type AuthContextValue = {
  /** loading: 저장해 둔 토큰을 확인하는 중 (앱 시작 직후) */
  status: AuthStatus;
  /** 내 정보. 서버에 연결하지 못한 상태로 시작했다면 null일 수 있습니다. */
  me: Me | null;
  signIn: (email: string, password: string) => Promise<void>;
  signUp: (email: string, password: string, nickname: string) => Promise<void>;
  signOut: () => Promise<void>;
  /** 내 정보(통계 포함)를 서버에서 다시 불러옵니다. */
  refreshMe: () => Promise<void>;
  /** 닉네임 변경처럼 이미 받아 온 내 정보를 그대로 반영합니다. */
  setMe: (me: Me) => void;
};

const AuthContext = createContext<AuthContextValue | null>(null);

/**
 * 로그인 상태를 앱 전체에 제공합니다.
 * - 앱을 켜면 기기에 저장해 둔 토큰으로 자동 로그인을 시도합니다.
 * - Refresh Token까지 만료되면(api/client.ts의 인터셉터가 알려 줌) 로그인 화면으로 돌아갑니다.
 */
export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [status, setStatus] = useState<AuthStatus>("loading");
  const [me, setMe] = useState<Me | null>(null);

  const startSession = useCallback(async (tokens: Tokens) => {
    setSession(tokens);
    await saveTokens(tokens);
    setStatus("signedIn");
    try {
      setMe(await authApi.fetchMe());
    } catch {
      // 내 정보를 못 불러와도 로그인 자체는 성공입니다. 마이페이지에서 다시 불러옵니다.
    }
  }, []);

  const endSession = useCallback(async () => {
    setSession(null);
    setMe(null);
    setStatus("signedOut");
    await clearTokens();
  }, []);

  // 앱 시작: 저장된 토큰으로 자동 로그인
  useEffect(() => {
    let cancelled = false;
    (async () => {
      const tokens = await loadTokens();
      if (cancelled) return;
      if (!tokens) {
        setStatus("signedOut");
        return;
      }
      setSession(tokens);
      try {
        // Access Token이 만료됐다면 인터셉터가 Refresh Token으로 갱신한 뒤 다시 요청합니다.
        const profile = await authApi.fetchMe();
        if (cancelled) return;
        setMe(profile);
        setStatus("signedIn");
      } catch (error) {
        if (cancelled) return;
        if (axios.isAxiosError(error) && error.response) {
          // 서버가 거부함: 토큰이 더 이상 유효하지 않습니다.
          await endSession();
        } else {
          // 서버에 연결하지 못함: 토큰은 그대로 두고 앱에 들어갑니다. 각 화면이 다시 시도할 수 있습니다.
          setStatus("signedIn");
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [endSession]);

  // 세션 만료 알림 구독
  useEffect(() => {
    onSessionExpired(() => {
      void endSession();
    });
    return () => onSessionExpired(null);
  }, [endSession]);

  // 아래 함수들은 화면의 useEffect/useFocusEffect 의존성으로 쓰이므로, 렌더링마다 새로 만들어지지 않게 고정합니다.
  // (me가 바뀔 때마다 refreshMe가 새 함수가 되면 "불러오기 → me 변경 → 다시 불러오기"가 끝없이 반복됩니다.)
  const signIn = useCallback(
    async (email: string, password: string) => startSession(await authApi.login(email, password)),
    [startSession],
  );
  const signUp = useCallback(
    async (email: string, password: string, nickname: string) =>
      startSession(await authApi.signup(email, password, nickname)),
    [startSession],
  );
  const refreshMe = useCallback(async () => {
    setMe(await authApi.fetchMe());
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({ status, me, signIn, signUp, signOut: endSession, refreshMe, setMe }),
    [status, me, signIn, signUp, endSession, refreshMe],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext);
  if (!value) throw new Error("useAuth는 AuthProvider 안에서만 쓸 수 있습니다.");
  return value;
}
