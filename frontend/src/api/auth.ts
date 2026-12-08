import { api } from "./client";
import type { Me, Tokens } from "./types";

export async function login(email: string, password: string): Promise<Tokens> {
  const { data } = await api.post<Tokens>("/api/auth/login", { email, password });
  return data;
}

export async function signup(email: string, password: string, nickname: string): Promise<Tokens> {
  const { data } = await api.post<Tokens>("/api/auth/signup", { email, password, nickname });
  return data;
}

/** 내 정보와 독서 통계 */
export async function fetchMe(): Promise<Me> {
  const { data } = await api.get<Me>("/api/users/me");
  return data;
}

export async function updateNickname(nickname: string): Promise<Me> {
  const { data } = await api.patch<Me>("/api/users/me", { nickname });
  return data;
}
