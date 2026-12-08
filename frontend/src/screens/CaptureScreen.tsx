import React, { useCallback, useRef, useState } from "react";
import { ActivityIndicator, Linking, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { CameraView, useCameraPermissions } from "expo-camera";
import * as ImagePicker from "expo-image-picker";
import { useIsFocused } from "@react-navigation/native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { CameraOff, Flashlight, FlashlightOff, Images, X } from "lucide-react-native";

import { prepareImage } from "../features/scan/prepareImage";
import type { RootStackScreenProps } from "../navigation/types";
import { colors } from "../theme";
import { notify } from "../utils/dialogs";

/**
 * 페이지 촬영 화면
 * 책의 한 쪽을 찍거나 앨범에서 골라, 문장 고르기 화면으로 넘깁니다.
 */
export default function CaptureScreen({ navigation, route }: RootStackScreenProps<"Capture">) {
  const { userBookId, bookTitle } = route.params;
  const insets = useSafeAreaInsets();
  const isFocused = useIsFocused();
  const cameraRef = useRef<CameraView>(null);

  const [permission, requestPermission] = useCameraPermissions();
  const [cameraReady, setCameraReady] = useState(false);
  const [torch, setTorch] = useState(false);
  const [busy, setBusy] = useState(false);

  /** 찍거나 고른 사진을 업로드용으로 다듬어 다음 화면으로 넘깁니다. */
  const proceed = useCallback(
    async (uri: string) => {
      const photo = await prepareImage(uri);
      // 뒤로 가기를 누르면 카메라가 아니라 책 화면으로 돌아가도록 이 화면을 교체합니다.
      navigation.replace("SentencePicker", { userBookId, bookTitle, photo });
    },
    [navigation, userBookId, bookTitle],
  );

  const takePhoto = async () => {
    if (!cameraRef.current || !cameraReady || busy) return;
    setBusy(true);
    try {
      const picture = await cameraRef.current.takePictureAsync({ quality: 0.9 });
      await proceed(picture.uri);
    } catch {
      notify("사진을 찍지 못했습니다", "다시 시도해 주세요.");
      setBusy(false);
    }
  };

  const pickFromLibrary = async () => {
    if (busy) return;
    try {
      const result = await ImagePicker.launchImageLibraryAsync({ mediaTypes: ["images"], quality: 1 });
      if (result.canceled || result.assets.length === 0) return;
      setBusy(true);
      await proceed(result.assets[0].uri);
    } catch {
      notify("사진을 불러오지 못했습니다", "다른 사진으로 다시 시도해 주세요.");
      setBusy(false);
    }
  };

  const granted = permission?.granted === true;

  return (
    <View style={styles.container}>
      {granted && isFocused ? (
        <CameraView
          ref={cameraRef}
          style={StyleSheet.absoluteFill}
          facing="back"
          enableTorch={torch}
          onCameraReady={() => setCameraReady(true)}
        />
      ) : null}

      {/* 상단: 닫기 · 책 제목 · 조명 */}
      <View style={[styles.topBar, { paddingTop: insets.top + 8 }]}>
        <TouchableOpacity
          style={styles.roundButton}
          onPress={() => navigation.goBack()}
          accessibilityRole="button"
          accessibilityLabel="닫기"
        >
          <X color="#FFF" size={22} />
        </TouchableOpacity>
        <Text style={styles.title} numberOfLines={1}>
          {bookTitle}
        </Text>
        {granted ? (
          <TouchableOpacity
            style={styles.roundButton}
            onPress={() => setTorch((on) => !on)}
            accessibilityRole="button"
            accessibilityLabel={torch ? "조명 끄기" : "조명 켜기"}
          >
            {torch ? <Flashlight color="#FFD54F" size={20} /> : <FlashlightOff color="#FFF" size={20} />}
          </TouchableOpacity>
        ) : (
          <View style={styles.roundButtonPlaceholder} />
        )}
      </View>

      {/* 가운데: 권한 안내 */}
      {permission === null ? (
        <View style={styles.center}>
          <ActivityIndicator color="#FFF" />
        </View>
      ) : !granted ? (
        <View style={styles.center}>
          <CameraOff color="rgba(255,255,255,0.7)" size={40} />
          <Text style={styles.permissionTitle}>카메라를 쓸 수 없습니다</Text>
          <Text style={styles.permissionText}>
            책 페이지를 촬영하려면 카메라 권한이 필요합니다.{"\n"}이미 찍어 둔 사진이 있다면 앨범에서 골라도 됩니다.
          </Text>
          <TouchableOpacity
            style={styles.permissionButton}
            onPress={() => (permission.canAskAgain ? requestPermission() : Linking.openSettings())}
            accessibilityRole="button"
          >
            <Text style={styles.permissionButtonText}>
              {permission.canAskAgain ? "카메라 권한 허용" : "설정에서 권한 켜기"}
            </Text>
          </TouchableOpacity>
        </View>
      ) : (
        <View style={styles.guide} pointerEvents="none">
          <Text style={styles.guideText}>책 한 쪽이 화면에 가득 차도록 찍어 주세요</Text>
        </View>
      )}

      {/* 하단: 앨범 · 셔터 */}
      <View style={[styles.bottomBar, { paddingBottom: insets.bottom + 24 }]}>
        <TouchableOpacity
          style={styles.sideButton}
          onPress={pickFromLibrary}
          disabled={busy}
          accessibilityRole="button"
          accessibilityLabel="앨범에서 고르기"
        >
          <Images color="#FFF" size={24} />
          <Text style={styles.sideButtonText}>앨범</Text>
        </TouchableOpacity>

        <TouchableOpacity
          style={[styles.shutter, (!granted || !cameraReady || busy) && styles.shutterDisabled]}
          onPress={takePhoto}
          disabled={!granted || !cameraReady || busy}
          accessibilityRole="button"
          accessibilityLabel="촬영"
        >
          <View style={styles.shutterInner} />
        </TouchableOpacity>

        <View style={styles.sideButton} />
      </View>

      {busy ? (
        <View style={styles.busyOverlay}>
          <ActivityIndicator color="#FFF" size="large" />
          <Text style={styles.busyText}>사진을 준비하는 중…</Text>
        </View>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: "#000" },
  topBar: {
    position: "absolute",
    top: 0,
    left: 0,
    right: 0,
    flexDirection: "row",
    alignItems: "center",
    paddingHorizontal: 16,
    paddingBottom: 12,
    gap: 12,
    backgroundColor: "rgba(0,0,0,0.35)",
  },
  roundButton: {
    width: 40,
    height: 40,
    borderRadius: 20,
    backgroundColor: "rgba(0,0,0,0.45)",
    alignItems: "center",
    justifyContent: "center",
  },
  roundButtonPlaceholder: { width: 40, height: 40 },
  title: { flex: 1, color: "#FFF", fontSize: 15, fontWeight: "600", textAlign: "center" },
  center: { flex: 1, alignItems: "center", justifyContent: "center", paddingHorizontal: 32, gap: 10 },
  permissionTitle: { color: "#FFF", fontSize: 17, fontWeight: "700", marginTop: 6 },
  permissionText: { color: "rgba(255,255,255,0.75)", fontSize: 14, lineHeight: 21, textAlign: "center" },
  permissionButton: {
    marginTop: 10,
    backgroundColor: colors.primary,
    paddingHorizontal: 20,
    paddingVertical: 12,
    borderRadius: 22,
  },
  permissionButtonText: { color: "#FFF", fontWeight: "700", fontSize: 15 },
  guide: { position: "absolute", left: 0, right: 0, bottom: 170, alignItems: "center", paddingHorizontal: 24 },
  guideText: {
    color: "#FFF",
    fontSize: 13,
    textAlign: "center",
    backgroundColor: "rgba(0,0,0,0.45)",
    paddingHorizontal: 12,
    paddingVertical: 6,
    borderRadius: 14,
    overflow: "hidden",
  },
  bottomBar: {
    position: "absolute",
    left: 0,
    right: 0,
    bottom: 0,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 32,
    paddingTop: 20,
    backgroundColor: "rgba(0,0,0,0.35)",
  },
  sideButton: { width: 64, alignItems: "center", gap: 4 },
  sideButtonText: { color: "#FFF", fontSize: 12 },
  shutter: {
    width: 76,
    height: 76,
    borderRadius: 38,
    borderWidth: 4,
    borderColor: "#FFF",
    alignItems: "center",
    justifyContent: "center",
  },
  shutterDisabled: { opacity: 0.4 },
  shutterInner: { width: 60, height: 60, borderRadius: 30, backgroundColor: "#FFF" },
  busyOverlay: {
    ...StyleSheet.absoluteFillObject,
    backgroundColor: "rgba(0,0,0,0.6)",
    alignItems: "center",
    justifyContent: "center",
    gap: 12,
  },
  busyText: { color: "#FFF", fontSize: 14 },
});
