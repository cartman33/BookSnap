import React, { useCallback, useState } from "react";
import {
  ActivityIndicator,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from "react-native";
import { useFocusEffect } from "@react-navigation/native";
import { Check, LogOut, Pencil, Search, X } from "lucide-react-native";

import { updateNickname } from "../api/auth";
import { getErrorMessage } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import type { TabScreenProps } from "../navigation/types";
import { cardShadow, colors, fonts } from "../theme";
import { formatDate } from "../utils/date";
import { confirm, notify } from "../utils/dialogs";

/**
 * 마이페이지 화면
 * 내 정보와 독서 통계를 보여주고, 닉네임 변경 · 문장 검색 · 로그아웃을 제공합니다.
 */
export default function MyPageScreen({ navigation }: TabScreenProps<"MyPageTab">) {
  const { me, refreshMe, setMe, signOut } = useAuth();
  const [refreshing, setRefreshing] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [editing, setEditing] = useState(false);
  const [nickname, setNickname] = useState("");
  const [savingNickname, setSavingNickname] = useState(false);

  const load = useCallback(async () => {
    try {
      await refreshMe();
      setLoadError(null);
    } catch (e) {
      setLoadError(getErrorMessage(e, "내 정보를 불러오지 못했습니다."));
    } finally {
      setRefreshing(false);
    }
  }, [refreshMe]);

  // 기록을 남기고 돌아오면 통계가 바뀌어 있어야 하므로, 탭에 들어올 때마다 다시 불러옵니다.
  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load]),
  );

  const startEditing = () => {
    setNickname(me?.nickname ?? "");
    setEditing(true);
  };

  const saveNickname = async () => {
    const next = nickname.trim();
    if (next.length === 0 || savingNickname) return;
    if (next === me?.nickname) {
      setEditing(false);
      return;
    }
    setSavingNickname(true);
    try {
      setMe(await updateNickname(next));
      setEditing(false);
    } catch (e) {
      notify("닉네임을 바꾸지 못했습니다", getErrorMessage(e));
    } finally {
      setSavingNickname(false);
    }
  };

  const logout = async () => {
    if (await confirm("로그아웃할까요?", undefined, { confirmText: "로그아웃" })) {
      await signOut();
    }
  };

  if (!me) {
    return (
      <View style={styles.center}>
        {loadError ? (
          <>
            <Text style={styles.errorText}>{loadError}</Text>
            <TouchableOpacity style={styles.retryButton} onPress={load} accessibilityRole="button">
              <Text style={styles.retryText}>다시 시도</Text>
            </TouchableOpacity>
            <TouchableOpacity onPress={logout} accessibilityRole="button">
              <Text style={styles.logoutLink}>로그아웃</Text>
            </TouchableOpacity>
          </>
        ) : (
          <ActivityIndicator color={colors.primary} />
        )}
      </View>
    );
  }

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      keyboardShouldPersistTaps="handled"
      refreshControl={
        <RefreshControl
          refreshing={refreshing}
          onRefresh={() => {
            setRefreshing(true);
            void load();
          }}
          tintColor={colors.primary}
        />
      }
    >
      {/* 프로필 */}
      <View style={styles.card}>
        {editing ? (
          <View style={styles.nicknameRow}>
            <TextInput
              style={styles.nicknameInput}
              value={nickname}
              onChangeText={setNickname}
              maxLength={30}
              autoFocus
              returnKeyType="done"
              onSubmitEditing={saveNickname}
              editable={!savingNickname}
              accessibilityLabel="닉네임"
            />
            <TouchableOpacity
              style={styles.iconButton}
              onPress={saveNickname}
              disabled={savingNickname || nickname.trim().length === 0}
              accessibilityRole="button"
              accessibilityLabel="닉네임 저장"
            >
              {savingNickname ? (
                <ActivityIndicator color={colors.primary} size="small" />
              ) : (
                <Check color={colors.primary} size={20} />
              )}
            </TouchableOpacity>
            <TouchableOpacity
              style={styles.iconButton}
              onPress={() => setEditing(false)}
              disabled={savingNickname}
              accessibilityRole="button"
              accessibilityLabel="닉네임 변경 취소"
            >
              <X color={colors.textMuted} size={20} />
            </TouchableOpacity>
          </View>
        ) : (
          <View style={styles.nicknameRow}>
            <Text style={styles.nickname} numberOfLines={1}>
              {me.nickname}
            </Text>
            <TouchableOpacity
              style={styles.iconButton}
              onPress={startEditing}
              accessibilityRole="button"
              accessibilityLabel="닉네임 변경"
            >
              <Pencil color={colors.textMuted} size={16} />
            </TouchableOpacity>
          </View>
        )}
        <Text style={styles.email}>{me.email}</Text>
        <Text style={styles.since}>{formatDate(me.createdAt)}부터 문장을 모으고 있습니다</Text>
      </View>

      {/* 독서 통계 */}
      <View style={styles.statsRow}>
        <Stat label="모은 문장" value={me.stats.recordCount} />
        <Stat label="서재의 책" value={me.stats.bookCount} />
        <Stat label="완독" value={me.stats.completedCount} />
      </View>
      {loadError ? <Text style={styles.staleNotice}>최신 정보를 불러오지 못했습니다. 화면을 당겨 다시 시도해 주세요.</Text> : null}

      {/* 메뉴 */}
      <View style={styles.card}>
        <TouchableOpacity
          style={styles.menuItem}
          onPress={() => navigation.navigate("RecordSearch")}
          accessibilityRole="button"
        >
          <Search color={colors.primaryDark} size={18} />
          <Text style={styles.menuText}>모은 문장 검색</Text>
        </TouchableOpacity>
        <View style={styles.divider} />
        <TouchableOpacity style={styles.menuItem} onPress={logout} accessibilityRole="button">
          <LogOut color={colors.danger} size={18} />
          <Text style={[styles.menuText, styles.menuTextDanger]}>로그아웃</Text>
        </TouchableOpacity>
      </View>
    </ScrollView>
  );
}

function Stat({ label, value }: { label: string; value: number }) {
  return (
    <View style={styles.stat}>
      <Text style={styles.statValue}>{value}</Text>
      <Text style={styles.statLabel}>{label}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: 16, gap: 14 },
  center: {
    flex: 1,
    alignItems: "center",
    justifyContent: "center",
    backgroundColor: colors.background,
    padding: 32,
    gap: 12,
  },
  card: { backgroundColor: colors.surface, borderRadius: 14, padding: 18, gap: 6, ...cardShadow },
  nicknameRow: { flexDirection: "row", alignItems: "center", gap: 6 },
  nickname: { flexShrink: 1, fontFamily: fonts.serif, fontSize: 22, color: colors.text },
  nicknameInput: {
    flex: 1,
    minWidth: 0,
    fontSize: 18,
    color: colors.text,
    backgroundColor: colors.background,
    borderRadius: 8,
    paddingHorizontal: 10,
    paddingVertical: 8,
  },
  iconButton: { padding: 8 },
  email: { fontSize: 14, color: colors.textSecondary },
  since: { fontSize: 12, color: colors.textMuted, marginTop: 4 },

  statsRow: { flexDirection: "row", gap: 10 },
  stat: {
    flex: 1,
    backgroundColor: colors.surface,
    borderRadius: 14,
    paddingVertical: 16,
    alignItems: "center",
    gap: 4,
    ...cardShadow,
  },
  statValue: { fontSize: 24, fontWeight: "800", color: colors.primary },
  statLabel: { fontSize: 12, color: colors.textSecondary },
  staleNotice: { fontSize: 12, color: colors.danger, textAlign: "center" },

  menuItem: { flexDirection: "row", alignItems: "center", gap: 10, paddingVertical: 10 },
  menuText: { fontSize: 15, color: colors.text },
  menuTextDanger: { color: colors.danger },
  divider: { height: 1, backgroundColor: colors.border },

  errorText: { fontSize: 14, color: colors.textSecondary, textAlign: "center" },
  retryButton: { backgroundColor: colors.primary, paddingHorizontal: 18, paddingVertical: 10, borderRadius: 20 },
  retryText: { color: "#FFF", fontWeight: "700" },
  logoutLink: { fontSize: 13, color: colors.textMuted, textDecorationLine: "underline", marginTop: 8 },
});
