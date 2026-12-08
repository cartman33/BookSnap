import React, { useEffect, useRef, useState } from "react";
import { Pressable, Share, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import * as Clipboard from "expo-clipboard";
import { Image } from "expo-image";
import { Check, Copy, Pencil, Share2, Trash2 } from "lucide-react-native";

import type { RecordItem } from "../api/types";
import { cardShadow, colors, fonts } from "../theme";
import { formatDateTime } from "../utils/date";
import PhotoViewer from "./PhotoViewer";

type Props = {
  record: RecordItem;
  /** 여러 책의 기록이 섞이는 화면(캘린더, 검색)에서는 책 제목을 함께 보여줍니다. */
  showBook?: boolean;
  onPressBook?: (record: RecordItem) => void;
  onEdit?: (record: RecordItem) => void;
  onDelete?: (record: RecordItem) => void;
};

/** 공유·복사할 때 쓰는 글: 문장 + 출처(책 제목, 쪽) */
function quoteWithSource(record: RecordItem): string {
  const page = record.pageNumber ? `, ${record.pageNumber}쪽` : "";
  return `${record.extractedText}\n\n— 『${record.book.title}』${page}`;
}

/**
 * 독서 기록 한 건을 피드 카드로 보여줍니다. (기록 일시, 쪽 번호, 페이지 사진, 추출한 문장)
 */
function RecordCard({ record, showBook = false, onPressBook, onEdit, onDelete }: Props) {
  const [viewerOpen, setViewerOpen] = useState(false);
  const [copied, setCopied] = useState(false);
  const copiedTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(
    () => () => {
      if (copiedTimer.current) clearTimeout(copiedTimer.current);
    },
    [],
  );

  const copy = async () => {
    try {
      await Clipboard.setStringAsync(record.extractedText);
    } catch {
      return; // 클립보드 권한이 없는 환경 (일부 웹 브라우저)
    }
    setCopied(true);
    if (copiedTimer.current) clearTimeout(copiedTimer.current);
    copiedTimer.current = setTimeout(() => setCopied(false), 1500);
  };

  const share = async () => {
    try {
      await Share.share({ message: quoteWithSource(record) });
    } catch {
      // 사용자가 공유를 취소했거나 공유 기능이 없는 환경(일부 웹 브라우저)
    }
  };

  return (
    <View style={styles.card}>
      <View style={styles.header}>
        <Text style={styles.meta}>{formatDateTime(record.createdAt)}</Text>
        {record.pageNumber ? <Text style={styles.page}>p.{record.pageNumber}</Text> : null}
      </View>

      {showBook ? (
        <TouchableOpacity
          disabled={!onPressBook}
          onPress={() => onPressBook?.(record)}
          accessibilityRole="button"
          accessibilityLabel={`${record.book.title} 기록 보기`}
        >
          <Text style={styles.bookTitle} numberOfLines={1}>
            『{record.book.title}』
          </Text>
        </TouchableOpacity>
      ) : null}

      {record.imageUrl ? (
        <Pressable onPress={() => setViewerOpen(true)} accessibilityRole="imagebutton" accessibilityLabel="페이지 사진 크게 보기">
          <Image
            source={{ uri: record.imageUrl, cacheKey: record.imageKey ?? undefined }}
            style={styles.photo}
            contentFit="cover"
            transition={150}
          />
        </Pressable>
      ) : null}

      <Text style={styles.quote} selectable>
        {record.extractedText}
      </Text>

      <View style={styles.actions}>
        <ActionButton label={copied ? "복사됨" : "복사"} onPress={copy}>
          {copied ? <Check color={colors.primary} size={16} /> : <Copy color={colors.textSecondary} size={16} />}
        </ActionButton>
        <ActionButton label="공유" onPress={share}>
          <Share2 color={colors.textSecondary} size={16} />
        </ActionButton>
        <View style={styles.spacer} />
        {onEdit ? (
          <ActionButton label="수정" onPress={() => onEdit(record)}>
            <Pencil color={colors.textSecondary} size={16} />
          </ActionButton>
        ) : null}
        {onDelete ? (
          <ActionButton label="삭제" onPress={() => onDelete(record)}>
            <Trash2 color={colors.danger} size={16} />
          </ActionButton>
        ) : null}
      </View>

      <PhotoViewer
        photo={viewerOpen && record.imageUrl ? { uri: record.imageUrl, cacheKey: record.imageKey } : null}
        onClose={() => setViewerOpen(false)}
      />
    </View>
  );
}

function ActionButton({ label, onPress, children }: { label: string; onPress: () => void; children: React.ReactNode }) {
  return (
    <TouchableOpacity
      style={styles.action}
      onPress={onPress}
      hitSlop={{ top: 8, bottom: 8, left: 4, right: 4 }}
      accessibilityRole="button"
      accessibilityLabel={label}
    >
      {children}
      <Text style={styles.actionLabel}>{label}</Text>
    </TouchableOpacity>
  );
}

export default React.memo(RecordCard);

const styles = StyleSheet.create({
  card: {
    backgroundColor: colors.surface,
    borderRadius: 14,
    padding: 16,
    marginHorizontal: 16,
    marginBottom: 14,
    gap: 12,
    ...cardShadow,
  },
  header: { flexDirection: "row", alignItems: "center", justifyContent: "space-between" },
  meta: { fontSize: 12, color: colors.textMuted },
  page: {
    fontSize: 12,
    fontWeight: "700",
    color: colors.primary,
    backgroundColor: colors.border,
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: 10,
    overflow: "hidden",
  },
  bookTitle: { fontSize: 13, fontWeight: "600", color: colors.primaryDark },
  photo: { width: "100%", aspectRatio: 4 / 3, borderRadius: 10, backgroundColor: colors.border },
  quote: { fontFamily: fonts.serif, fontSize: 16, lineHeight: 27, color: colors.text },
  actions: { flexDirection: "row", alignItems: "center", gap: 14, marginTop: 2 },
  action: { flexDirection: "row", alignItems: "center", gap: 4 },
  actionLabel: { fontSize: 12, color: colors.textSecondary },
  spacer: { flex: 1 },
});
