import React from "react";
import { StyleSheet, Text, TouchableOpacity, View } from "react-native";

import { colors } from "../theme";

type Props = {
  icon?: React.ReactNode;
  title: string;
  description?: string;
  /** 다시 시도, 첫 기록 남기기 같은 버튼 */
  actionLabel?: string;
  onAction?: () => void;
};

/**
 * 목록이 비어 있거나 불러오지 못했을 때 보여주는 안내입니다.
 */
export default function EmptyState({ icon, title, description, actionLabel, onAction }: Props) {
  return (
    <View style={styles.container}>
      {icon}
      <Text style={styles.title}>{title}</Text>
      {description ? <Text style={styles.description}>{description}</Text> : null}
      {actionLabel && onAction ? (
        <TouchableOpacity style={styles.button} onPress={onAction} accessibilityRole="button">
          <Text style={styles.buttonText}>{actionLabel}</Text>
        </TouchableOpacity>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  container: { alignItems: "center", paddingVertical: 48, paddingHorizontal: 32, gap: 8 },
  title: { fontSize: 16, fontWeight: "600", color: colors.textSecondary, textAlign: "center", marginTop: 4 },
  description: { fontSize: 14, color: colors.textMuted, textAlign: "center", lineHeight: 20 },
  button: {
    marginTop: 12,
    paddingHorizontal: 18,
    paddingVertical: 10,
    borderRadius: 20,
    backgroundColor: colors.primary,
  },
  buttonText: { color: "#FFF", fontWeight: "700", fontSize: 14 },
});
