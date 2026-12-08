import React from "react";
import { StyleProp, StyleSheet, View, ViewStyle } from "react-native";
import { Image } from "expo-image";
import { BookOpen } from "lucide-react-native";

import { colors } from "../theme";

type Props = {
  uri: string | null | undefined;
  style?: StyleProp<ViewStyle>;
};

/**
 * 책 표지. 표지 이미지가 없거나 불러오지 못하면 책 모양 아이콘을 대신 보여줍니다.
 */
export default function BookCover({ uri, style }: Props) {
  const [failed, setFailed] = React.useState(false);
  // 목록에서 재사용되어 다른 책을 그리게 되면 실패 표시를 지웁니다.
  React.useEffect(() => setFailed(false), [uri]);
  const hasImage = !!uri && !failed;

  return (
    <View style={[styles.frame, style]}>
      {hasImage ? (
        <Image
          source={{ uri }}
          style={StyleSheet.absoluteFill}
          contentFit="cover"
          transition={150}
          onError={() => setFailed(true)}
          accessibilityLabel="책 표지"
        />
      ) : (
        <BookOpen color={colors.primary} size={28} />
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  frame: {
    backgroundColor: colors.border,
    borderRadius: 6,
    overflow: "hidden",
    alignItems: "center",
    justifyContent: "center",
  },
});
