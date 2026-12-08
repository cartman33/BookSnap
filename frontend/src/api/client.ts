import axios, { AxiosError, InternalAxiosRequestConfig } from "axios";

import { saveTokens } from "../auth/tokenStorage";
import type { Tokens } from "./types";

/**
 * 백엔드 서버의 기본 URL을 결정합니다.
 * 환경 변수 EXPO_PUBLIC_API_BASE_URL을 우선적으로 사용하며, 없을 경우 로컬 호스트를 기본값으로 사용합니다.
 */
function resolveBaseUrl() {
  const envUrl = process.env.EXPO_PUBLIC_API_BASE_URL;
  if (envUrl && envUrl.trim().length > 0) return envUrl.trim().replace(/\/+$/, "");

  // 로컬 개발 환경을 위한 폴백 설정
  // - Android 에뮬레이터: http://10.0.2.2:9090
  // - iOS 시뮬레이터 및 웹: http://localhost:9090
  return "http://localhost:9090";
}

export const API_BASE_URL = resolveBaseUrl();

/**
 * Axios 인스턴스 설정
 * 모든 API 요청은 이 인스턴스를 통해 수행됩니다.
 *
 * Content-Type은 고정하지 않습니다. axios가 본문 종류(JSON 객체, FormData)에 맞춰 정합니다.
 * (기본값을 application/json으로 고정해 두면 사진 업로드용 FormData까지 JSON으로 바뀌어 전송됩니다.)
 */
export const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15_000, // 요청 제한 시간 15초
});

// ---------------------------------------------------------------- 세션(토큰) 관리

let session: Tokens | null = null;
let sessionExpiredHandler: (() => void) | null = null;
/** 동시에 여러 요청이 401을 받아도 토큰 갱신은 한 번만 하도록, 진행 중인 갱신을 공유합니다. */
let refreshInFlight: Promise<Tokens> | null = null;

/**
 * 로그인/로그아웃 시 호출합니다. 이후 모든 요청에 Access Token이 실립니다.
 */
export function setSession(tokens: Tokens | null) {
  session = tokens;
  if (tokens) {
    api.defaults.headers.common.Authorization = `Bearer ${tokens.accessToken}`;
  } else {
    delete api.defaults.headers.common.Authorization;
  }
}

/**
 * Refresh Token까지 만료되어 다시 로그인해야 할 때 불릴 함수를 등록합니다.
 */
export function onSessionExpired(handler: (() => void) | null) {
  sessionExpiredHandler = handler;
}

type RetriableRequest = InternalAxiosRequestConfig & { _retried?: boolean };

function isAuthEndpoint(url: string | undefined) {
  return !!url && url.includes("/api/auth/");
}

async function refreshSession(refreshToken: string): Promise<Tokens> {
  // 인터셉터가 다시 걸리지 않도록 api 인스턴스가 아닌 기본 axios로 호출합니다.
  const { data } = await axios.post<Tokens>(
    `${API_BASE_URL}/api/auth/refresh`,
    { refreshToken },
    { timeout: 15_000 },
  );
  setSession(data);
  await saveTokens(data);
  return data;
}

/**
 * Access Token이 만료되어 401을 받으면 Refresh Token으로 토큰을 다시 발급받고, 실패했던 요청을 한 번 더 보냅니다.
 * 갱신까지 거부되면(Refresh Token 만료) 로그인 화면으로 돌아가도록 알립니다.
 */
api.interceptors.response.use(undefined, async (error: AxiosError) => {
  const original = error.config as RetriableRequest | undefined;
  const refreshToken = session?.refreshToken;

  if (
    error.response?.status !== 401 ||
    !original ||
    original._retried ||
    isAuthEndpoint(original.url) ||
    !refreshToken
  ) {
    throw error;
  }
  original._retried = true;

  let tokens: Tokens;
  try {
    refreshInFlight ??= refreshSession(refreshToken).finally(() => {
      refreshInFlight = null;
    });
    tokens = await refreshInFlight;
  } catch (refreshError) {
    // 서버가 갱신을 거부한 경우에만 로그아웃합니다. 네트워크가 잠깐 끊긴 것이라면 로그인은 유지합니다.
    if (axios.isAxiosError(refreshError) && refreshError.response) {
      setSession(null);
      sessionExpiredHandler?.();
    }
    throw error;
  }

  original.headers.Authorization = `Bearer ${tokens.accessToken}`;
  return api.request(original);
});

/**
 * 서버가 내려준 에러 메시지({"message": "..."})를 꺼냅니다. 없으면 상황에 맞는 기본 문구를 돌려줍니다.
 */
export function getErrorMessage(error: unknown, fallback = "오류가 발생했습니다. 잠시 후 다시 시도해 주세요."): string {
  if (axios.isAxiosError(error)) {
    const message = (error.response?.data as { message?: unknown } | undefined)?.message;
    if (typeof message === "string" && message.trim().length > 0) return message;
    if (!error.response) return "서버에 연결할 수 없습니다. 네트워크 상태를 확인해 주세요.";
  }
  return fallback;
}
