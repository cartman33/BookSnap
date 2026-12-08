import React from "react";
import { Modal, Pressable, StyleSheet, Text } from "react-native";
import { Image } from "expo-image";

type Props = {
  /** 보여줄 사진. null이면 닫힌 상태입니다. */
  photo: { uri: string; cacheKey?: string | null } | null;
  onClose: () => void;
};

/**
 * 기록에 딸린 페이지 사진을 화면 가득 보여줍니다. 아무 곳이나 누르면 닫힙니다.
 */
export default function PhotoViewer({ photo, onClose }: Props) {
  return (
    <Modal visible={photo !== null} transparent animationType="fade" onRequestClose={onClose}>
      <Pressable style={styles.backdrop} onPress={onClose} accessibilityRole="button" accessibilityLabel="사진 닫기">
        {photo ? (
          <Image
            source={{ uri: photo.uri, cacheKey: photo.cacheKey ?? undefined }}
            style={styles.image}
            contentFit="contain"
          />
        ) : null}
        <Text style={styles.hint}>화면을 누르면 닫힙니다</Text>
      </Pressable>
    </Modal>
  );
}

const styles = StyleSheet.create({
  backdrop: { flex: 1, backgroundColor: "rgba(0, 0, 0, 0.92)", justifyContent: "center" },
  image: { width: "100%", height: "86%" },
  hint: { color: "rgba(255, 255, 255, 0.6)", textAlign: "center", fontSize: 12, marginTop: 8 },
});
