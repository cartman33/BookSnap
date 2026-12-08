import React, { useState, useMemo } from "react";
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
  StyleSheet,
  Text,
  TextInput,
  View,
  TouchableOpacity,
} from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";

import { getErrorMessage } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { fonts } from "../theme";

type Mode = "login" | "signup";

/** 서버의 검증 규칙(LoginRequest/SignupRequest)과 같은 기준으로 미리 확인합니다. */
function validate(mode: Mode, email: string, password: string): string | null {
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) return "이메일 주소를 확인해 주세요.";
  if (password.length < 8) return mode === "signup" ? "비밀번호는 8자 이상으로 정해 주세요." : "비밀번호는 8자 이상입니다.";
  return null;
}

/**
 * 로그인/회원가입 화면
 */
export default function LoginScreen() {
  const { signIn, signUp } = useAuth();
  const [mode, setMode] = useState<Mode>("login");
  const [loading, setLoading] = useState(false);
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [nickname, setNickname] = useState("");
  const [errorText, setErrorText] = useState<string | null>(null);

  const submitLabel = useMemo(() => (mode === "login" ? "로그인" : "회원가입"), [mode]);

  const switchMode = (next: Mode) => {
    setMode(next);
    setErrorText(null);
  };

  const onSubmit = async () => {
    if (loading) return;
    const trimmedEmail = email.trim();
    const invalid = validate(mode, trimmedEmail, password);
    if (invalid) {
      setErrorText(invalid);
      return;
    }

    try {
      setLoading(true);
      setErrorText(null);

      if (mode === "login") {
        await signIn(trimmedEmail, password);
      } else {
        await signUp(trimmedEmail, password, nickname.trim() || "사용자");
      }
      // 성공하면 AuthProvider의 상태가 바뀌면서 App.tsx가 메인 화면으로 전환합니다.
    } catch (e) {
      setErrorText(getErrorMessage(e));
      setLoading(false);
    }
  };

  return (
    <SafeAreaView style={styles.safe}>
      <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === "ios" ? "padding" : undefined}>
        <View style={styles.container}>
          <Text style={styles.title}>BookSnap</Text>
          <Text style={styles.subTitle}>나만의 문장 수집 다이어리</Text>

          <View style={styles.toggleRow}>
            <TouchableOpacity
              style={[styles.toggleBtn, mode === "login" && styles.activeToggle]}
              onPress={() => switchMode("login")}
            >
              <Text style={[styles.toggleText, mode === "login" && styles.activeToggleText]}>로그인</Text>
            </TouchableOpacity>
            <TouchableOpacity
              style={[styles.toggleBtn, mode === "signup" && styles.activeToggle]}
              onPress={() => switchMode("signup")}
            >
              <Text style={[styles.toggleText, mode === "signup" && styles.activeToggleText]}>회원가입</Text>
            </TouchableOpacity>
          </View>

          <View style={styles.form}>
            <TextInput
              style={styles.input}
              value={email}
              onChangeText={setEmail}
              autoCapitalize="none"
              autoCorrect={false}
              keyboardType="email-address"
              textContentType="emailAddress"
              placeholder="이메일"
              placeholderTextColor="#999"
            />
            <TextInput
              style={styles.input}
              value={password}
              onChangeText={setPassword}
              secureTextEntry
              textContentType={mode === "login" ? "password" : "newPassword"}
              placeholder={mode === "login" ? "비밀번호" : "비밀번호 (8자 이상)"}
              placeholderTextColor="#999"
              onSubmitEditing={mode === "login" ? onSubmit : undefined}
              returnKeyType={mode === "login" ? "done" : "next"}
            />
            {mode === "signup" && (
              <TextInput
                style={styles.input}
                value={nickname}
                onChangeText={setNickname}
                maxLength={30}
                placeholder="닉네임"
                placeholderTextColor="#999"
                onSubmitEditing={onSubmit}
                returnKeyType="done"
              />
            )}
          </View>

          {errorText && <Text style={styles.error}>{errorText}</Text>}

          <TouchableOpacity
            style={styles.submitBtn}
            onPress={onSubmit}
            disabled={loading}
            accessibilityRole="button"
          >
            {loading ? <ActivityIndicator color="#FFF" /> : <Text style={styles.submitBtnText}>{submitLabel}</Text>}
          </TouchableOpacity>
        </View>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: "#FAF7F2" },
  flex: { flex: 1 },
  container: { flex: 1, padding: 30, justifyContent: "center" },
  title: { fontFamily: fonts.serif, fontSize: 38, color: "#8E806A", textAlign: "center", marginBottom: 8 },
  subTitle: { fontSize: 16, color: "#666", textAlign: "center", marginBottom: 40 },
  toggleRow: { flexDirection: "row", marginBottom: 30, backgroundColor: "#E8E2D6", borderRadius: 12, padding: 4 },
  toggleBtn: { flex: 1, paddingVertical: 10, alignItems: "center", borderRadius: 8 },
  activeToggle: { backgroundColor: "#FFF" },
  toggleText: { color: "#8E806A", fontWeight: "600" },
  activeToggleText: { color: "#1F1F1F" },
  form: { gap: 12, marginBottom: 20 },
  input: {
    backgroundColor: "#FFF",
    borderWidth: 1,
    borderColor: "#DDD",
    borderRadius: 10,
    padding: 15,
    fontSize: 16,
    color: "#1F1F1F",
  },
  error: { color: "#B00020", textAlign: "center", marginBottom: 10 },
  submitBtn: { backgroundColor: "#8E806A", borderRadius: 10, padding: 16, alignItems: "center" },
  submitBtnText: { color: "#FFF", fontSize: 18, fontWeight: "700" },
});
