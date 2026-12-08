import React, { useState } from "react";
import {
  View,
  Text,
  StyleSheet,
  TextInput,
  FlatList,
  TouchableOpacity,
  ActivityIndicator,
  Keyboard,
} from "react-native";
import { Search, Plus } from "lucide-react-native";

import { addToLibrary as addBookToLibrary, searchBooks } from "../api/books";
import { getErrorMessage } from "../api/client";
import type { BookSearchResult } from "../api/types";
import BookCover from "../components/BookCover";
import type { RootStackScreenProps } from "../navigation/types";
import { colors } from "../theme";
import { notify } from "../utils/dialogs";

/**
 * 도서 검색 화면
 * 카카오 검색 API를 통해 책을 검색하고 서재에 추가합니다.
 */
export default function BookSearchScreen({ navigation }: RootStackScreenProps<"BookSearch">) {
  const [query, setQuery] = useState("");
  const [results, setResults] = useState<BookSearchResult[]>([]);
  const [loading, setLoading] = useState(false);
  /** 검색을 한 번이라도 했는가 ("검색 결과가 없습니다"를 처음부터 보여주지 않기 위함) */
  const [searched, setSearched] = useState(false);
  /** 서재에 추가하는 중인 책의 ISBN (같은 책을 연달아 누르는 것을 막습니다) */
  const [addingIsbn, setAddingIsbn] = useState<string | null>(null);

  const onSearch = async () => {
    const keyword = query.trim();
    if (!keyword) return;
    Keyboard.dismiss();
    try {
      setLoading(true);
      setResults(await searchBooks(keyword));
      setSearched(true);
    } catch (e) {
      notify("에러", getErrorMessage(e, "도서 검색에 실패했습니다."));
    } finally {
      setLoading(false);
    }
  };

  const addToLibrary = async (book: BookSearchResult) => {
    if (addingIsbn) return;
    setAddingIsbn(book.isbn);
    try {
      await addBookToLibrary(book);
      // 서재 화면은 돌아갈 때 목록을 다시 불러옵니다.
      navigation.goBack();
    } catch (e) {
      notify("알림", getErrorMessage(e, "서재 추가 중 오류가 발생했습니다."));
    } finally {
      setAddingIsbn(null);
    }
  };

  const renderItem = ({ item }: { item: BookSearchResult }) => (
    <View style={styles.resultCard}>
      <BookCover uri={item.thumbnailUrl} style={styles.thumbnail} />
      <View style={styles.info}>
        <Text style={styles.title} numberOfLines={2}>{item.title}</Text>
        <Text style={styles.author} numberOfLines={1}>
          {[item.author, item.publisher].filter(Boolean).join(" | ")}
        </Text>
      </View>
      <TouchableOpacity
        style={styles.addButton}
        onPress={() => addToLibrary(item)}
        disabled={addingIsbn !== null}
        accessibilityRole="button"
        accessibilityLabel={`${item.title} 서재에 추가`}
      >
        {addingIsbn === item.isbn ? (
          <ActivityIndicator color={colors.primary} />
        ) : (
          <Plus color="#8E806A" size={24} />
        )}
      </TouchableOpacity>
    </View>
  );

  return (
    <View style={styles.container}>
      {/* 검색 바 */}
      <View style={styles.searchBar}>
        <Search color="#999" size={20} style={styles.searchIcon} />
        <TextInput
          style={styles.input}
          placeholder="책 제목 또는 저자를 입력하세요"
          placeholderTextColor="#999"
          value={query}
          onChangeText={setQuery}
          onSubmitEditing={onSearch}
          returnKeyType="search"
          autoFocus
        />
        <TouchableOpacity style={styles.searchBtn} onPress={onSearch}>
          <Text style={styles.searchBtnText}>검색</Text>
        </TouchableOpacity>
      </View>

      {loading ? (
        <ActivityIndicator style={styles.center} color="#8E806A" />
      ) : (
        <FlatList
          data={results}
          keyExtractor={(item) => item.isbn}
          renderItem={renderItem}
          contentContainerStyle={styles.list}
          keyboardShouldPersistTaps="handled"
          ListEmptyComponent={
            searched ? <Text style={styles.empty}>검색 결과가 없습니다.</Text> : null
          }
        />
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: "#FAF7F2" },
  center: { flex: 1, justifyContent: "center", alignItems: "center" },
  searchBar: {
    flexDirection: "row",
    padding: 16,
    alignItems: "center",
    backgroundColor: "#FFF",
    borderBottomWidth: 1,
    borderBottomColor: "#EEE",
  },
  searchIcon: { marginRight: 8 },
  input: {
    flex: 1,
    height: 40,
    backgroundColor: "#F5F5F5",
    borderRadius: 20,
    paddingHorizontal: 16,
    fontSize: 14,
    color: "#1F1F1F",
  },
  searchBtn: { marginLeft: 12 },
  searchBtnText: { color: "#8E806A", fontWeight: "700" },
  list: { padding: 16 },
  resultCard: {
    flexDirection: "row",
    backgroundColor: "#FFF",
    borderRadius: 12,
    padding: 12,
    marginBottom: 12,
    alignItems: "center",
    elevation: 2,
    shadowColor: "#000",
    shadowOffset: { width: 0, height: 1 },
    shadowOpacity: 0.1,
    shadowRadius: 2,
  },
  thumbnail: { width: 60, height: 90, borderRadius: 4 },
  info: { flex: 1, marginLeft: 12, gap: 4 },
  title: { fontSize: 15, fontWeight: "600", color: "#1F1F1F" },
  author: { fontSize: 13, color: "#666" },
  addButton: { padding: 8, minWidth: 40, alignItems: "center" },
  empty: { textAlign: "center", marginTop: 40, color: "#999" },
});
