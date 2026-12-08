import React, { useCallback, useState } from "react";
import {
  View,
  Text,
  StyleSheet,
  FlatList,
  TouchableOpacity,
  ActivityIndicator,
  RefreshControl,
} from "react-native";
import { useFocusEffect } from "@react-navigation/native";
import { BookPlus, Library } from "lucide-react-native";

import { fetchLibrary } from "../api/books";
import { getErrorMessage } from "../api/client";
import type { MyBook } from "../api/types";
import BookCover from "../components/BookCover";
import EmptyState from "../components/EmptyState";
import type { TabScreenProps } from "../navigation/types";
import { colors } from "../theme";

/**
 * 내 서재 화면
 * 사용자가 등록한 도서 목록을 보여줍니다. 책을 누르면 그 책의 기록(도서별 피드)으로 들어갑니다.
 */
export default function LibraryScreen({ navigation }: TabScreenProps<"LibraryTab">) {
  const [books, setBooks] = useState<MyBook[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const fetchBooks = useCallback(async () => {
    try {
      setBooks(await fetchLibrary());
      setError(null);
    } catch (e) {
      setError(getErrorMessage(e, "서재를 불러오지 못했습니다."));
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  // 책을 추가하거나 기록을 남기고 돌아왔을 때도 최신 상태가 보이도록, 화면에 들어올 때마다 다시 불러옵니다.
  useFocusEffect(
    useCallback(() => {
      void fetchBooks();
    }, [fetchBooks]),
  );

  const onRefresh = () => {
    setRefreshing(true);
    void fetchBooks();
  };

  const renderItem = ({ item }: { item: MyBook }) => (
    <TouchableOpacity
      style={styles.bookCard}
      onPress={() => navigation.navigate("BookDetail", { userBookId: item.userBookId, title: item.title })}
      accessibilityRole="button"
      accessibilityLabel={`${item.title}, 문장 ${item.recordCount}개`}
    >
      <BookCover uri={item.thumbnailUrl} style={styles.thumbnail} />
      <View style={styles.bookInfo}>
        <Text style={styles.bookTitle} numberOfLines={2}>
          {item.title}
        </Text>
        {item.author ? (
          <Text style={styles.bookAuthor} numberOfLines={1}>
            {item.author}
          </Text>
        ) : null}
        <View style={styles.badgeRow}>
          <View style={styles.statusBadge}>
            <Text style={styles.statusText}>
              {item.status === "READING" ? "읽는 중" : "완독"}
            </Text>
          </View>
          {item.recordCount > 0 ? <Text style={styles.recordCount}>문장 {item.recordCount}개</Text> : null}
        </View>
      </View>
    </TouchableOpacity>
  );

  return (
    <View style={styles.container}>
      {loading ? (
        <ActivityIndicator style={styles.center} color={colors.primary} />
      ) : (
        <FlatList
          data={books}
          keyExtractor={(item) => item.userBookId.toString()}
          renderItem={renderItem}
          numColumns={2}
          contentContainerStyle={styles.listContent}
          refreshControl={
            <RefreshControl refreshing={refreshing} onRefresh={onRefresh} tintColor={colors.primary} />
          }
          ListEmptyComponent={
            error ? (
              <EmptyState title="서재를 불러오지 못했습니다" description={error} actionLabel="다시 시도" onAction={onRefresh} />
            ) : (
              <EmptyState
                icon={<Library color={colors.primary} size={36} />}
                title="서재가 비어 있습니다."
                description="읽고 싶은 책을 검색해 추가해보세요!"
                actionLabel="책 검색하기"
                onAction={() => navigation.navigate("BookSearch")}
              />
            )
          }
        />
      )}

      {/* 도서 검색 화면으로 이동하는 플로팅 버튼 */}
      <TouchableOpacity
        style={styles.fab}
        onPress={() => navigation.navigate("BookSearch")}
        accessibilityRole="button"
        accessibilityLabel="책 추가"
      >
        <BookPlus color="#FFF" size={24} />
      </TouchableOpacity>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: "#FAF7F2" },
  center: { flex: 1, justifyContent: "center", alignItems: "center" },
  listContent: { padding: 10, paddingBottom: 96 },
  bookCard: {
    flex: 0.5,
    backgroundColor: "#FFF",
    margin: 6,
    borderRadius: 12,
    padding: 10,
    // 그림자 효과 (iOS)
    shadowColor: "#000",
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.1,
    shadowRadius: 4,
    // 그림자 효과 (Android)
    elevation: 3,
  },
  thumbnail: {
    width: "100%",
    height: 180,
    borderRadius: 8,
    marginBottom: 8,
  },
  bookInfo: { gap: 4 },
  bookTitle: { fontSize: 14, fontWeight: "600", color: "#1F1F1F" },
  bookAuthor: { fontSize: 12, color: "#666" },
  badgeRow: { flexDirection: "row", alignItems: "center", gap: 8, marginTop: 4 },
  statusBadge: {
    alignSelf: "flex-start",
    backgroundColor: "#E8E2D6",
    paddingHorizontal: 6,
    paddingVertical: 2,
    borderRadius: 4,
  },
  statusText: { fontSize: 10, color: "#8E806A", fontWeight: "700" },
  recordCount: { fontSize: 11, color: "#8E806A", fontWeight: "600" },
  fab: {
    position: "absolute",
    right: 20,
    bottom: 20,
    backgroundColor: "#8E806A",
    width: 56,
    height: 56,
    borderRadius: 28,
    justifyContent: "center",
    alignItems: "center",
    elevation: 5,
    shadowColor: "#000",
    shadowOffset: { width: 0, height: 3 },
    shadowOpacity: 0.3,
    shadowRadius: 4,
  },
});
