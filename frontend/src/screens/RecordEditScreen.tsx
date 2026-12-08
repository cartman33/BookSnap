import React, { useEffect, useState } from "react";
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from "react-native";
import { usePreventRemove } from "@react-navigation/native";
import { Image } from "expo-image";
import { useSafeAreaInsets } from "react-native-safe-area-context";

import { getErrorMessage } from "../api/client";
import { updateRecord } from "../api/records";
import type { RootStackScreenProps } from "../navigation/types";
import { colors, fonts } from "../theme";
import { confirm, notify } from "../utils/dialogs";

/**
 * 기록 수정 화면
 * OCR이 잘못 읽은 글자를 고치거나 쪽 번호를 바꿉니다. 사진은 바꾸지 않습니다.
 */
export default function RecordEditScreen({ navigation, route }: RootStackScreenProps<"RecordEdit">) {
  const { record } = route.params;
  const insets = useSafeAreaInsets();

  const [text, setText] = useState(record.extractedText);
  const [page, setPage] = useState(record.pageNumber ? String(record.pageNumber) : "");
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);

  const originalPage = record.pageNumber ? String(record.pageNumber) : "";
  const changed = text.trim() !== record.extractedText || page !== originalPage;
  const canSave = changed && text.trim().length > 0 && !saving && !saved;

  const save = async () => {
    if (!canSave) return;
    const pageNumber = page.length > 0 ? Number(page) : null;
    if (pageNumber !== null && (!Number.isInteger(pageNumber) || pageNumber < 1)) {
      notify("쪽 번호를 확인해 주세요", "1 이상의 숫자로 입력해 주세요.");
      return;
    }
    setSaving(true);
    try {
      await updateRecord(record.id, { pageNumber, extractedText: text.trim() });
      setSaved(true); // 아래 effect가 이전 화면으로 돌아갑니다.
    } catch (e) {
      notify("저장하지 못했습니다", getErrorMessage(e));
      setSaving(false);
    }
  };

  useEffect(() => {
    if (saved) navigation.goBack();
  }, [saved, navigation]);

  usePreventRemove(changed && !saved, ({ data }) => {
    confirm("수정한 내용을 버릴까요?", undefined, { confirmText: "버리기", destructive: true }).then((leave) => {
      if (leave) navigation.dispatch(data.action);
    });
  });

  return (
    <KeyboardAvoidingView
      style={styles.container}
      behavior={Platform.OS === "ios" ? "padding" : undefined}
      keyboardVerticalOffset={insets.top + 44}
    >
      <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
        <Text style={styles.bookTitle} numberOfLines={2}>
          『{record.book.title}』
        </Text>

        {record.imageUrl ? (
          <Image
            source={{ uri: record.imageUrl, cacheKey: record.imageKey ?? undefined }}
            style={styles.photo}
            contentFit="contain"
          />
        ) : null}

        <Text style={styles.label}>문장</Text>
        <TextInput
          style={styles.textInput}
          value={text}
          onChangeText={setText}
          multiline
          maxLength={5000}
          textAlignVertical="top"
          editable={!saving}
          accessibilityLabel="문장"
        />

        <Text style={styles.label}>쪽 번호</Text>
        <View style={styles.pageField}>
          <Text style={styles.pageLabel}>p.</Text>
          <TextInput
            style={styles.pageInput}
            value={page}
            onChangeText={(value) => setPage(value.replace(/[^0-9]/g, "").slice(0, 5))}
            placeholder="비워 둘 수 있습니다"
            placeholderTextColor={colors.textMuted}
            keyboardType="number-pad"
            returnKeyType="done"
            editable={!saving}
            accessibilityLabel="쪽 번호"
          />
        </View>
      </ScrollView>

      <View style={[styles.footer, { paddingBottom: Math.max(insets.bottom, 12) }]}>
        <TouchableOpacity
          style={[styles.saveButton, !canSave && styles.saveButtonDisabled]}
          onPress={save}
          disabled={!canSave}
          accessibilityRole="button"
          accessibilityLabel="수정 내용 저장"
        >
          {saving ? <ActivityIndicator color="#FFF" /> : <Text style={styles.saveText}>저장</Text>}
        </TouchableOpacity>
      </View>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: 16, gap: 10 },
  bookTitle: { fontSize: 14, fontWeight: "600", color: colors.primaryDark },
  photo: { width: "100%", height: 220, borderRadius: 10, backgroundColor: "#2B2824" },
  label: { fontSize: 13, fontWeight: "700", color: colors.primaryDark, marginTop: 8 },
  textInput: {
    minHeight: 140,
    fontFamily: fonts.serif,
    fontSize: 16,
    lineHeight: 26,
    color: colors.text,
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: 10,
    paddingHorizontal: 12,
    paddingVertical: 10,
  },
  pageField: {
    flexDirection: "row",
    alignItems: "center",
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: 10,
    paddingHorizontal: 12,
    height: 46,
  },
  pageLabel: { fontSize: 15, color: colors.textSecondary, marginRight: 4 },
  pageInput: { flex: 1, minWidth: 0, fontSize: 15, color: colors.text, paddingVertical: 0 },
  footer: {
    paddingHorizontal: 16,
    paddingTop: 12,
    backgroundColor: colors.surface,
    borderTopWidth: 1,
    borderTopColor: colors.border,
  },
  saveButton: {
    height: 48,
    borderRadius: 10,
    backgroundColor: colors.primary,
    alignItems: "center",
    justifyContent: "center",
  },
  saveButtonDisabled: { opacity: 0.45 },
  saveText: { color: "#FFF", fontSize: 16, fontWeight: "700" },
});
