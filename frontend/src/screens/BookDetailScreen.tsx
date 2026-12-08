import React, { useCallback, useState } from "react";
import { ActivityIndicator, FlatList, RefreshControl, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { useFocusEffect } from "@react-navigation/native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { BookCheck, BookOpen, Camera, Quote, Trash2 } from "lucide-react-native";

import { fetchMyBook, removeFromLibrary, updateBookStatus } from "../api/books";
import { getErrorMessage } from "../api/client";
import { deleteRecord, fetchBookFeed } from "../api/records";
import type { MyBook, RecordItem } from "../api/types";
import BookCover from "../components/BookCover";
import EmptyState from "../components/EmptyState";
import RecordCard from "../components/RecordCard";
import type { RootStackScreenProps } from "../navigation/types";
import { cardShadow, colors, fonts } from "../theme";
import { formatDate } from "../utils/date";
import { confirm, notify } from "../utils/dialogs";

/**
 * 도서별 피드 화면 (SRS 4.4)
 * 책 한 권에 남긴 기록을 최신순으로 보여주고, '기록 추가'로 카메라를 엽니다.
 */
export default function BookDetailScreen({ navigation, route }: RootStackScreenProps<"BookDetail">) {
  const { userBookId, title } = route.params;
  const insets = useSafeAreaInsets();

  const [book, setBook] = useState<MyBook | null>(null);
  const [records, setRecords] = useState<RecordItem[]>([]);
  const [page, setPage] = useState(0);
  const [hasNext, setHasNext] = useState(false);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [updatingStatus, setUpdatingStatus] = useState(false);

  const load = useCallback(async () => {
    try {
      const [bookData, feed] = await Promise.all([fetchMyBook(userBookId), fetchBookFeed(userBookId, 0)]);
      setBook(bookData);
      setRecords(feed.items);
      setHasNext(feed.hasNext);
      setPage(0);
      setError(null);
    } catch (e) {
      setError(getErrorMessage(e, "기록을 불러오지 못했습니다."));
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, [userBookId]);

  // 기록을 추가·수정하고 돌아왔을 때도 최신 상태가 보이도록, 화면에 들어올 때마다 다시 불러옵니다.
  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load]),
  );

  const loadMore = async () => {
    if (!hasNext || loadingMore || loading || refreshing) return;
    setLoadingMore(true);
    try {
      const feed = await fetchBookFeed(userBookId, page + 1);
      setRecords((previous) => {
        // 그 사이 새 기록이 생겨 페이지가 밀렸다면 같은 기록이 다시 올 수 있습니다.
        const known = new Set(previous.map((record) => record.id));
        return [...previous, ...feed.items.filter((record) => !known.has(record.id))];
      });
      setHasNext(feed.hasNext);
      setPage(feed.page);
    } catch {
      // 다음 페이지를 못 불러온 경우: 목록 끝에 다시 닿으면 재시도합니다.
    } finally {
      setLoadingMore(false);
    }
  };

  const toggleStatus = async () => {
    if (!book || updatingStatus) return;
    setUpdatingStatus(true);
    try {
      setBook(await updateBookStatus(userBookId, book.status === "READING" ? "COMPLETED" : "READING"));
    } catch (e) {
      notify("상태를 바꾸지 못했습니다", getErrorMessage(e));
    } finally {
      setUpdatingStatus(false);
    }
  };

  const removeBook = async () => {
    const count = book?.recordCount ?? records.length;
    const ok = await confirm(
      "서재에서 삭제할까요?",
      count > 0 ? `이 책에 남긴 기록 ${count}개와 사진도 함께 삭제됩니다.` : undefined,
      { confirmText: "삭제", destructive: true },
    );
    if (!ok) return;
    try {
      await removeFromLibrary(userBookId);
      navigation.goBack();
    } catch (e) {
      notify("삭제하지 못했습니다", getErrorMessage(e));
    }
  };

  const removeRecord = useCallback(async (record: RecordItem) => {
    const ok = await confirm("이 기록을 삭제할까요?", "삭제한 기록과 사진은 되돌릴 수 없습니다.", {
      confirmText: "삭제",
      destructive: true,
    });
    if (!ok) return;
    try {
      await deleteRecord(record.id);
      setRecords((previous) => previous.filter((item) => item.id !== record.id));
      setBook((previous) => (previous ? { ...previous, recordCount: Math.max(0, previous.recordCount - 1) } : previous));
    } catch (e) {
      notify("삭제하지 못했습니다", getErrorMessage(e));
    }
  }, []);

  const editRecord = useCallback(
    (record: RecordItem) => navigation.navigate("RecordEdit", { record }),
    [navigation],
  );

  const openCamera = () => navigation.navigate("Capture", { userBookId, bookTitle: book?.title ?? title });

  if (loading) {
    return (
      <View style={styles.center}>
        <ActivityIndicator color={colors.primary} />
      </View>
    );
  }

  if (error && !book) {
    return (
      <View style={styles.center}>
        <EmptyState title="불러오지 못했습니다" description={error} actionLabel="다시 시도" onAction={load} />
      </View>
    );
  }

  const header = book ? (
    <View style={styles.header}>
      <View style={styles.bookRow}>
        <BookCover uri={book.thumbnailUrl} style={styles.cover} />
        <View style={styles.bookInfo}>
          <Text style={styles.bookTitle}>{book.title}</Text>
          {book.author ? <Text style={styles.bookMeta}>{book.author}</Text> : null}
          {book.publisher ? <Text style={styles.bookMeta}>{book.publisher}</Text> : null}
          <Text style={styles.bookStats}>
            문장 {book.recordCount}개
            {book.lastRecordAt ? ` · 마지막 기록 ${formatDate(book.lastRecordAt)}` : ""}
          </Text>
        </View>
      </View>

      <View style={styles.manageRow}>
        <TouchableOpacity
          style={[styles.statusButton, book.status === "COMPLETED" && styles.statusButtonDone]}
          onPress={toggleStatus}
          disabled={updatingStatus}
          accessibilityRole="button"
          accessibilityLabel={book.status === "READING" ? "완독으로 표시" : "읽는 중으로 되돌리기"}
        >
          {book.status === "COMPLETED" ? (
            <BookCheck color="#FFF" size={16} />
          ) : (
            <BookOpen color={colors.primaryDark} size={16} />
          )}
          <Text style={[styles.statusText, book.status === "COMPLETED" && styles.statusTextDone]}>
            {book.status === "COMPLETED" ? "완독" : "읽는 중"}
          </Text>
        </TouchableOpacity>
        <Text style={styles.statusHint}>
          {book.status === "COMPLETED" ? "누르면 읽는 중으로 되돌립니다" : "다 읽었다면 눌러서 완독으로 표시하세요"}
        </Text>
        <TouchableOpacity
          style={styles.removeButton}
          onPress={removeBook}
          hitSlop={{ top: 8, bottom: 8, left: 8, right: 8 }}
          accessibilityRole="button"
          accessibilityLabel="서재에서 삭제"
        >
          <Trash2 color={colors.textMuted} size={18} />
        </TouchableOpacity>
      </View>
      {error ? <Text style={styles.inlineError}>{error}</Text> : null}
    </View>
  ) : null;

  return (
    <View style={styles.container}>
      <FlatList
        data={records}
        keyExtractor={(item) => String(item.id)}
        renderItem={({ item }) => <RecordCard record={item} onEdit={editRecord} onDelete={removeRecord} />}
        ListHeaderComponent={header}
        ListEmptyComponent={
          <EmptyState
            icon={<Quote color={colors.primary} size={32} />}
            title="아직 남긴 문장이 없습니다"
            description={"마음에 든 문장이 있는 쪽을 찍어 보세요.\n사진에서 문장을 골라 담을 수 있습니다."}
            actionLabel="첫 기록 남기기"
            onAction={openCamera}
          />
        }
        ListFooterComponent={loadingMore ? <ActivityIndicator style={styles.footer} color={colors.primary} /> : null}
        contentContainerStyle={{ paddingBottom: insets.bottom + 96 }}
        onEndReached={loadMore}
        onEndReachedThreshold={0.4}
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
      />

      {/* 기록 추가: 카메라를 엽니다 */}
      <TouchableOpacity
        style={[styles.fab, { bottom: insets.bottom + 20 }]}
        onPress={openCamera}
        accessibilityRole="button"
        accessibilityLabel="기록 추가"
      >
        <Camera color="#FFF" size={20} />
        <Text style={styles.fabText}>기록 추가</Text>
      </TouchableOpacity>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  center: { flex: 1, justifyContent: "center", alignItems: "center", backgroundColor: colors.background },
  header: { padding: 16, gap: 14 },
  bookRow: { flexDirection: "row", gap: 14 },
  cover: { width: 84, height: 122 },
  bookInfo: { flex: 1, gap: 4, justifyContent: "center" },
  bookTitle: { fontFamily: fonts.serif, fontSize: 19, lineHeight: 27, color: colors.text },
  bookMeta: { fontSize: 13, color: colors.textSecondary },
  bookStats: { fontSize: 12, color: colors.primary, fontWeight: "600", marginTop: 4 },
  manageRow: { flexDirection: "row", alignItems: "center", gap: 10 },
  statusButton: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    backgroundColor: colors.border,
    paddingHorizontal: 12,
    paddingVertical: 7,
    borderRadius: 16,
  },
  statusButtonDone: { backgroundColor: colors.primary },
  statusText: { fontSize: 13, fontWeight: "700", color: colors.primaryDark },
  statusTextDone: { color: "#FFF" },
  statusHint: { flex: 1, fontSize: 12, color: colors.textMuted },
  removeButton: { padding: 4 },
  inlineError: { fontSize: 12, color: colors.danger },
  footer: { marginVertical: 16 },
  fab: {
    position: "absolute",
    right: 20,
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
    backgroundColor: colors.primary,
    paddingHorizontal: 18,
    height: 52,
    borderRadius: 26,
    ...cardShadow,
    shadowOpacity: 0.25,
    elevation: 5,
  },
  fabText: { color: "#FFF", fontSize: 15, fontWeight: "700" },
});
