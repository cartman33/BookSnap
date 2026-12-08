import React, { useCallback, useRef, useState } from "react";
import {
  ActivityIndicator,
  FlatList,
  Keyboard,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from "react-native";
import { Search, SearchX } from "lucide-react-native";

import { getErrorMessage } from "../api/client";
import { deleteRecord, searchRecords } from "../api/records";
import type { RecordItem } from "../api/types";
import EmptyState from "../components/EmptyState";
import RecordCard from "../components/RecordCard";
import type { RootStackScreenProps } from "../navigation/types";
import { colors } from "../theme";
import { confirm, notify } from "../utils/dialogs";

/**
 * 문장 검색 화면
 * 지금까지 모은 문장 가운데 검색어가 들어 있는 기록을 찾습니다. (사진으로만 남겨 두면 할 수 없던 일입니다.)
 */
export default function RecordSearchScreen({ navigation }: RootStackScreenProps<"RecordSearch">) {
  const [query, setQuery] = useState("");
  /** 지금 화면에 보이는 결과를 만든 검색어 */
  const [searchedQuery, setSearchedQuery] = useState<string | null>(null);
  const [results, setResults] = useState<RecordItem[]>([]);
  const [page, setPage] = useState(0);
  const [hasNext, setHasNext] = useState(false);
  const [loading, setLoading] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const requestId = useRef(0);

  const search = async () => {
    const keyword = query.trim();
    if (keyword.length === 0) return;
    Keyboard.dismiss();

    const request = ++requestId.current;
    setLoading(true);
    setError(null);
    try {
      const data = await searchRecords(keyword, 0);
      if (request !== requestId.current) return;
      setResults(data.items);
      setHasNext(data.hasNext);
      setPage(0);
      setSearchedQuery(keyword);
    } catch (e) {
      if (request !== requestId.current) return;
      setError(getErrorMessage(e, "검색하지 못했습니다."));
    } finally {
      if (request === requestId.current) setLoading(false);
    }
  };

  const loadMore = async () => {
    if (!hasNext || loading || loadingMore || searchedQuery === null) return;
    const request = requestId.current;
    setLoadingMore(true);
    try {
      const data = await searchRecords(searchedQuery, page + 1);
      if (request !== requestId.current) return; // 그 사이 다른 검색을 시작함
      setResults((previous) => {
        const known = new Set(previous.map((record) => record.id));
        return [...previous, ...data.items.filter((record) => !known.has(record.id))];
      });
      setHasNext(data.hasNext);
      setPage(data.page);
    } catch {
      // 목록 끝에 다시 닿으면 재시도합니다.
    } finally {
      setLoadingMore(false);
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
      setResults((previous) => previous.filter((item) => item.id !== record.id));
    } catch (e) {
      notify("삭제하지 못했습니다", getErrorMessage(e));
    }
  }, []);

  const openBook = useCallback(
    (record: RecordItem) =>
      navigation.navigate("BookDetail", { userBookId: record.userBookId, title: record.book.title }),
    [navigation],
  );

  return (
    <View style={styles.container}>
      <View style={styles.searchBar}>
        <Search color={colors.textMuted} size={20} />
        <TextInput
          style={styles.input}
          placeholder="기억나는 단어를 입력하세요"
          placeholderTextColor={colors.textMuted}
          value={query}
          onChangeText={setQuery}
          onSubmitEditing={search}
          returnKeyType="search"
          autoFocus
          maxLength={100}
          accessibilityLabel="검색어"
        />
        <TouchableOpacity onPress={search} disabled={query.trim().length === 0} accessibilityRole="button">
          <Text style={[styles.searchButton, query.trim().length === 0 && styles.searchButtonDisabled]}>검색</Text>
        </TouchableOpacity>
      </View>

      {loading ? (
        <ActivityIndicator style={styles.loading} color={colors.primary} />
      ) : (
        <FlatList
          data={results}
          keyExtractor={(item) => String(item.id)}
          renderItem={({ item }) => (
            <RecordCard record={item} showBook onPressBook={openBook} onDelete={removeRecord} />
          )}
          contentContainerStyle={styles.list}
          keyboardShouldPersistTaps="handled"
          onEndReached={loadMore}
          onEndReachedThreshold={0.4}
          ListHeaderComponent={
            searchedQuery !== null && results.length > 0 ? (
              <Text style={styles.resultSummary}>
                ‘{searchedQuery}’ 검색 결과{hasNext ? "" : ` ${results.length}개`}
              </Text>
            ) : null
          }
          ListFooterComponent={loadingMore ? <ActivityIndicator style={styles.footer} color={colors.primary} /> : null}
          ListEmptyComponent={
            error ? (
              <EmptyState title="검색하지 못했습니다" description={error} actionLabel="다시 시도" onAction={search} />
            ) : searchedQuery !== null ? (
              <EmptyState
                icon={<SearchX color={colors.primary} size={32} />}
                title={`‘${searchedQuery}’ 검색 결과가 없습니다`}
                description="다른 단어로 찾아보세요. 띄어쓰기까지 같아야 찾을 수 있습니다."
              />
            ) : (
              <EmptyState
                icon={<Search color={colors.border} size={32} />}
                title="모아 둔 문장에서 찾아보세요"
                description="문장에 들어 있던 단어 하나만 기억나도 찾을 수 있습니다."
              />
            )
          }
        />
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  searchBar: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
    paddingHorizontal: 16,
    paddingVertical: 12,
    backgroundColor: colors.surface,
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
  },
  input: {
    flex: 1,
    minWidth: 0,
    height: 40,
    backgroundColor: colors.background,
    borderRadius: 20,
    paddingHorizontal: 16,
    fontSize: 15,
    color: colors.text,
  },
  searchButton: { color: colors.primary, fontWeight: "700", fontSize: 15, paddingHorizontal: 4 },
  searchButtonDisabled: { color: colors.textMuted },
  loading: { marginTop: 48 },
  list: { paddingTop: 14, paddingBottom: 32 },
  resultSummary: { fontSize: 13, color: colors.textSecondary, paddingHorizontal: 20, paddingBottom: 12 },
  footer: { marginVertical: 16 },
});
