import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  ActivityIndicator,
  GestureResponderEvent,
  Image,
  KeyboardAvoidingView,
  LayoutChangeEvent,
  PanResponder,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from "react-native";
import { usePreventRemove } from "@react-navigation/native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { Eraser, RefreshCw, ZoomIn, ZoomOut } from "lucide-react-native";

import { getErrorMessage } from "../api/client";
import { createRecord } from "../api/records";
import { discardScan, uploadScan } from "../api/scans";
import type { OcrWord, ScanResult } from "../api/types";
import {
  applyRange,
  composeText,
  countSelected,
  fitContain,
  groupSentences,
  hitTest,
  isRangeSelected,
  rangeBetween,
  Range,
  SelectionMode,
  sentenceRange,
} from "../features/scan/selection";
import type { RootStackScreenProps } from "../navigation/types";
import { colors, fonts } from "../theme";
import { confirm, notify } from "../utils/dialogs";

/** 글자를 정확히 누르지 않아도 이 거리(px) 안의 가장 가까운 단어를 고릅니다. */
const TOUCH_TOLERANCE = 14;
/** 손가락이 이만큼(px) 움직이기 전까지는 끌기가 아니라 터치로 봅니다. */
const DRAG_SLOP = 8;
const ZOOM_SCALE = 2.2;
const NO_WORDS: OcrWord[] = [];

type Phase = "uploading" | "ready" | "failed";

/** 손가락을 대고 있는 동안의 상태 */
type Gesture = {
  /** 처음 닿은 화면 좌표 (끌기인지 터치인지 가르는 기준) */
  startPageX: number;
  startPageY: number;
  /** 사진 왼쪽 위 모서리의 화면 좌표. 화면 좌표에서 이 값을 빼면 사진 안에서의 위치가 됩니다. */
  originX: number;
  originY: number;
  /** 처음 닿은 단어 (빈 곳에서 시작했으면 null) */
  anchor: number | null;
  /** 지금 손가락 아래의 단어 */
  current: number | null;
  /** 손가락을 대기 전의 선택 상태 */
  base: boolean[];
  /** 이미 고른 곳에서 시작하면 지우개처럼 선택을 해제합니다. */
  erase: boolean;
  dragging: boolean;
};

/**
 * 문장 고르기 화면 (SRS 4.3 인터랙티브 텍스트 선택 UI)
 *
 * 촬영한 사진을 서버에 올려 OCR 결과를 받고, 사진 위에 글자 영역을 반투명 블록으로 겹쳐 보여줍니다.
 * 블록을 터치하거나 끌어서 고르면 아래 입력창에 문장이 자동으로 이어 붙습니다.
 */
export default function SentencePickerScreen({ navigation, route }: RootStackScreenProps<"SentencePicker">) {
  const { userBookId, photo } = route.params;
  const insets = useSafeAreaInsets();

  // ---------------------------------------------------------------- 상태
  // 업로드 + OCR
  const [phase, setPhase] = useState<Phase>("uploading");
  const [scan, setScan] = useState<ScanResult | null>(null);
  const [errorMessage, setErrorMessage] = useState("");
  const [attempt, setAttempt] = useState(0);

  // 선택
  const words = scan?.words ?? NO_WORDS;
  const sentenceOf = useMemo(() => groupSentences(words), [words]);
  const [mode, setMode] = useState<SelectionMode>("sentence");
  const [selected, setSelected] = useState<boolean[]>([]);
  /** 끌고 있는 동안에만 쓰는 미리보기. 손을 떼면 selected로 확정됩니다. */
  const [preview, setPreview] = useState<boolean[] | null>(null);
  const shown = preview ?? selected;

  // 문장 · 쪽 번호 · 저장
  const [text, setText] = useState("");
  const [page, setPage] = useState("");
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);

  const composed = useMemo(() => composeText(words, selected), [words, selected]);
  /** 입력창의 글을 사용자가 직접 고쳤는가 (고쳤다면 선택을 바꿔도 덮어쓰지 않습니다) */
  const editedByHand = text.trim().length > 0 && text !== composed;

  // 제스처 핸들러는 한 번만 만들어 두므로, 최신 값은 ref로 읽습니다.
  const scanRef = useRef<ScanResult | null>(null);
  const savedRef = useRef(false);
  const selectedRef = useRef(selected);
  selectedRef.current = selected;
  const textRef = useRef(text);
  textRef.current = text;

  /**
   * 선택을 확정합니다. 입력창이 비어 있거나 직전 선택과 같은 내용이면 새 선택으로 다시 조립하고,
   * 사용자가 직접 고쳐 쓴 상태라면 입력창은 건드리지 않습니다.
   */
  const commitSelection = useCallback(
    (next: boolean[]) => {
      const currentText = textRef.current;
      const inSync = currentText.trim().length === 0 || currentText === composeText(words, selectedRef.current);

      selectedRef.current = next;
      setSelected(next);
      if (inSync) {
        const nextText = composeText(words, next);
        textRef.current = nextText;
        setText(nextText);
      }
    },
    [words],
  );

  const liveRef = useRef({ words, sentenceOf, mode, width: 0, height: 0, commitSelection });
  liveRef.current.words = words;
  liveRef.current.sentenceOf = sentenceOf;
  liveRef.current.mode = mode;
  liveRef.current.commitSelection = commitSelection;

  // ---------------------------------------------------------------- 업로드 + OCR
  useEffect(() => {
    let cancelled = false;
    setPhase("uploading");
    uploadScan(photo.uri)
      .then((result) => {
        if (cancelled) {
          // 결과를 기다리는 사이 화면을 떠났다면 올라간 사진은 필요 없습니다.
          discardScan(result.imageKey).catch(() => {});
          return;
        }
        scanRef.current = result;
        setScan(result);
        setSelected(result.words.map(() => false));
        setPhase("ready");
      })
      .catch((error) => {
        if (cancelled) return;
        setErrorMessage(getErrorMessage(error, "사진을 올리지 못했습니다. 다시 시도해 주세요."));
        setPhase("failed");
      });
    return () => {
      cancelled = true;
    };
  }, [photo.uri, attempt]);

  // 저장하지 않고 화면을 떠나면 서버에 올려 둔 사진을 지웁니다.
  useEffect(
    () => () => {
      const uploaded = scanRef.current;
      if (uploaded && !savedRef.current) discardScan(uploaded.imageKey).catch(() => {});
    },
    [],
  );

  // ---------------------------------------------------------------- 사진 배치
  const [area, setArea] = useState({ width: 0, height: 0 });
  const [zoomed, setZoomed] = useState(false);
  const fitted = useMemo(() => fitContain(area, photo), [area, photo]);
  const scale = zoomed ? ZOOM_SCALE : 1;
  const displayWidth = fitted.width * scale;
  const displayHeight = fitted.height * scale;
  liveRef.current.width = displayWidth;
  liveRef.current.height = displayHeight;

  const onAreaLayout = (event: LayoutChangeEvent) => {
    const { width, height } = event.nativeEvent.layout;
    setArea((previous) => (previous.width === width && previous.height === height ? previous : { width, height }));
  };

  // ---------------------------------------------------------------- 터치 · 끌기
  const gestureRef = useRef<Gesture | null>(null);

  /** 화면 좌표(px)의 단어를 찾습니다. */
  const wordAt = (x: number, y: number): number | null => {
    const live = liveRef.current;
    if (live.width <= 0 || live.height <= 0) return null;
    return hitTest(
      live.words,
      x / live.width,
      y / live.height,
      TOUCH_TOLERANCE / live.width,
      TOUCH_TOLERANCE / live.height,
    );
  };

  /** 한 번 터치했을 때 고를 단위: 문장 모드면 문장 전체, 단어 모드면 그 단어 */
  const unitAt = (index: number): Range => {
    const live = liveRef.current;
    return live.mode === "sentence" ? sentenceRange(live.sentenceOf, index) : [index, index];
  };

  /** 터치: 고르지 않은 곳이면 고르고, 이미 고른 곳이면 해제합니다. */
  const toggleAt = (index: number) => {
    const current = selectedRef.current;
    const unit = unitAt(index);
    liveRef.current.commitSelection(applyRange(current, unit, !isRangeSelected(current, unit)));
  };

  /**
   * 끌고 있는 손가락의 화면 좌표를 반영합니다. 손가락 아래의 단어가 바뀌었으면 true를 돌려줍니다.
   */
  const trackDrag = (gesture: Gesture, pageX: number, pageY: number): boolean => {
    const moved = Math.abs(pageX - gesture.startPageX) + Math.abs(pageY - gesture.startPageY);
    if (!gesture.dragging && moved < DRAG_SLOP) return false;
    gesture.dragging = true;

    // 이동 중에는 locationX의 기준 뷰가 플랫폼마다 달라질 수 있어, 화면 좌표에서 사진의 위치를 빼서 구합니다.
    const hit = wordAt(pageX - gesture.originX, pageY - gesture.originY);
    if (hit === null || hit === gesture.current) return false;
    if (gesture.anchor === null) {
      // 빈 곳에서 끌기 시작했다면, 처음 만난 단어를 시작점으로 삼습니다.
      gesture.anchor = hit;
      gesture.erase = isRangeSelected(gesture.base, unitAt(hit));
    }
    gesture.current = hit;
    return true;
  };

  /** 끌기 시작한 단어부터 지금 손가락 아래의 단어까지 (anchor가 정해진 뒤에만 호출) */
  const dragRange = (gesture: Gesture): Range => {
    const live = liveRef.current;
    const anchor = gesture.anchor ?? 0;
    return rangeBetween(live.sentenceOf, anchor, gesture.current ?? anchor, live.mode);
  };

  // 핸들러 안에서는 ref만 읽으므로 한 번 만들어 계속 써도 항상 최신 상태로 동작합니다.
  const panResponder = useMemo(
    () =>
      PanResponder.create({
        onStartShouldSetPanResponder: () => true,
        onMoveShouldSetPanResponder: () => true,
        onPanResponderTerminationRequest: () => false,

        onPanResponderGrant: (event: GestureResponderEvent) => {
          // locationX/Y는 터치를 받은 뷰(사진을 덮은 투명한 층) 기준 좌표입니다.
          const { locationX, locationY, pageX, pageY } = event.nativeEvent;
          const anchor = wordAt(locationX, locationY);
          const base = selectedRef.current;
          gestureRef.current = {
            startPageX: pageX,
            startPageY: pageY,
            originX: pageX - locationX,
            originY: pageY - locationY,
            anchor,
            current: anchor,
            base,
            erase: anchor !== null && isRangeSelected(base, unitAt(anchor)),
            dragging: false,
          };
        },

        onPanResponderMove: (event: GestureResponderEvent) => {
          const gesture = gestureRef.current;
          if (!gesture) return;
          if (trackDrag(gesture, event.nativeEvent.pageX, event.nativeEvent.pageY)) {
            setPreview(applyRange(gesture.base, dragRange(gesture), !gesture.erase));
          }
        },

        onPanResponderRelease: (event: GestureResponderEvent) => {
          const gesture = gestureRef.current;
          gestureRef.current = null;
          setPreview(null);
          if (!gesture) return;

          // 손을 뗀 위치가 마지막 이동 이벤트의 위치와 다를 수 있으므로, 뗀 자리까지 반영합니다.
          trackDrag(gesture, event.nativeEvent.pageX, event.nativeEvent.pageY);
          if (gesture.anchor === null) return;

          if (gesture.dragging) {
            liveRef.current.commitSelection(applyRange(gesture.base, dragRange(gesture), !gesture.erase));
          } else {
            toggleAt(gesture.anchor);
          }
        },

        onPanResponderTerminate: () => {
          gestureRef.current = null;
          setPreview(null);
        },
      }),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [],
  );

  /**
   * 확대한 상태에서는 끌기가 사진 이동(스크롤)이므로 터치로만 고릅니다.
   * 손가락을 댄 자리에서 거의 움직이지 않고 떼었을 때만 터치로 보고, 움직이면 스크롤에 양보합니다.
   */
  const zoomTapRef = useRef<{ x: number; y: number; pageX: number; pageY: number } | null>(null);
  const zoomTapHandlers = useMemo(
    () => ({
      onStartShouldSetResponder: () => true,
      onResponderTerminationRequest: () => true,
      onResponderGrant: (event: GestureResponderEvent) => {
        const { locationX, locationY, pageX, pageY } = event.nativeEvent;
        zoomTapRef.current = { x: locationX, y: locationY, pageX, pageY };
      },
      onResponderRelease: (event: GestureResponderEvent) => {
        const start = zoomTapRef.current;
        zoomTapRef.current = null;
        if (!start) return;
        const moved = Math.abs(event.nativeEvent.pageX - start.pageX) + Math.abs(event.nativeEvent.pageY - start.pageY);
        if (moved >= DRAG_SLOP) return;
        const index = wordAt(start.x, start.y);
        if (index !== null) toggleAt(index);
      },
      onResponderTerminate: () => {
        zoomTapRef.current = null;
      },
    }),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [],
  );

  const clearSelection = () => commitSelection(words.map(() => false));

  // ---------------------------------------------------------------- 저장 · 나가기
  const canSave = phase === "ready" && text.trim().length > 0 && !saving && !saved;

  const save = async () => {
    if (!scan || !canSave) return;
    const pageNumber = page.length > 0 ? Number(page) : null;
    if (pageNumber !== null && (!Number.isInteger(pageNumber) || pageNumber < 1)) {
      notify("쪽 번호를 확인해 주세요", "1 이상의 숫자로 입력해 주세요.");
      return;
    }
    setSaving(true);
    try {
      await createRecord({ userBookId, pageNumber, imageKey: scan.imageKey, extractedText: text.trim() });
      savedRef.current = true;
      setSaved(true); // 아래 effect가 이전 화면(도서별 피드)으로 돌아갑니다.
    } catch (error) {
      notify("저장하지 못했습니다", getErrorMessage(error));
      setSaving(false);
    }
  };

  // 저장이 끝나면 돌아갑니다. (saved가 반영된 뒤에 이동해야 아래의 "나가기 확인"이 뜨지 않습니다.)
  useEffect(() => {
    if (saved) navigation.goBack();
  }, [saved, navigation]);

  // 고른 문장이 있는데 저장하지 않고 나가려 하면 한 번 확인합니다.
  usePreventRemove(text.trim().length > 0 && !saved, ({ data }) => {
    confirm("저장하지 않고 나갈까요?", "고른 문장이 사라집니다.", { confirmText: "나가기", destructive: true }).then(
      (leave) => {
        if (leave) navigation.dispatch(data.action);
      },
    );
  });

  // ---------------------------------------------------------------- 화면
  const selectedCount = countSelected(selected);

  const photoLayer = (
    <View style={{ width: displayWidth, height: displayHeight }}>
      <Image source={{ uri: photo.uri }} style={{ width: displayWidth, height: displayHeight }} resizeMode="stretch" />
      {words.map((word, index) => (
        <WordBlock
          key={index}
          left={word.box.x * displayWidth}
          top={word.box.y * displayHeight}
          width={word.box.width * displayWidth}
          height={word.box.height * displayHeight}
          selected={shown[index] === true}
        />
      ))}
      {/* 터치를 받는 투명한 층. 좌표 기준이 항상 사진의 왼쪽 위가 되도록 맨 위에 덮어 둡니다. */}
      {phase === "ready" ? (
        zoomed ? (
          <View style={StyleSheet.absoluteFill} {...zoomTapHandlers} accessibilityLabel="사진에서 문장 고르기" />
        ) : (
          <View style={StyleSheet.absoluteFill} {...panResponder.panHandlers} accessibilityLabel="사진에서 문장 고르기" />
        )
      ) : null}
    </View>
  );

  return (
    <KeyboardAvoidingView
      style={styles.container}
      behavior={Platform.OS === "ios" ? "padding" : undefined}
      keyboardVerticalOffset={insets.top + 44}
    >
      {/* 도구 줄: 고르는 단위 · 전체 해제 · 확대 */}
      <View style={styles.toolbar}>
        <View style={styles.segment}>
          <SegmentButton label="문장" active={mode === "sentence"} onPress={() => setMode("sentence")} />
          <SegmentButton label="단어" active={mode === "word"} onPress={() => setMode("word")} />
        </View>
        <View style={styles.toolbarSpacer} />
        <TouchableOpacity
          style={styles.tool}
          onPress={clearSelection}
          disabled={selectedCount === 0}
          accessibilityRole="button"
          accessibilityLabel="선택 모두 해제"
        >
          <Eraser color={selectedCount === 0 ? colors.textMuted : colors.primaryDark} size={18} />
          <Text style={[styles.toolText, selectedCount === 0 && styles.toolTextDisabled]}>전체 해제</Text>
        </TouchableOpacity>
        <TouchableOpacity
          style={styles.tool}
          onPress={() => setZoomed((value) => !value)}
          accessibilityRole="button"
          accessibilityLabel={zoomed ? "사진 축소" : "사진 확대"}
        >
          {zoomed ? <ZoomOut color={colors.primaryDark} size={18} /> : <ZoomIn color={colors.primaryDark} size={18} />}
          <Text style={styles.toolText}>{zoomed ? "축소" : "확대"}</Text>
        </TouchableOpacity>
      </View>

      {/* 사진 + OCR 블록 */}
      <View style={styles.photoArea} onLayout={onAreaLayout}>
        {zoomed ? (
          <ScrollView style={styles.zoomScroll} contentContainerStyle={{ width: displayWidth, height: displayHeight }}>
            <ScrollView horizontal contentContainerStyle={{ width: displayWidth, height: displayHeight }}>
              {photoLayer}
            </ScrollView>
          </ScrollView>
        ) : (
          <View style={styles.fitCenter}>{photoLayer}</View>
        )}

        {phase === "uploading" ? (
          <View style={styles.overlay}>
            <ActivityIndicator color="#FFF" size="large" />
            <Text style={styles.overlayText}>글자를 읽는 중입니다…</Text>
          </View>
        ) : null}

        {phase === "failed" ? (
          <View style={styles.overlay}>
            <Text style={styles.overlayTitle}>글자를 읽지 못했습니다</Text>
            <Text style={styles.overlayText}>{errorMessage}</Text>
            <TouchableOpacity
              style={styles.retryButton}
              onPress={() => setAttempt((value) => value + 1)}
              accessibilityRole="button"
            >
              <RefreshCw color="#FFF" size={16} />
              <Text style={styles.retryText}>다시 시도</Text>
            </TouchableOpacity>
          </View>
        ) : null}
      </View>

      <Text style={styles.hint}>
        {phase !== "ready"
          ? " "
          : words.length === 0
            ? "사진에서 글자를 찾지 못했습니다. 아래에 직접 입력하거나 다시 촬영해 주세요."
            : zoomed
              ? "사진을 밀어서 옮기고, 고를 곳을 터치하세요."
              : mode === "sentence"
                ? "문장을 터치하면 통째로 담깁니다. 끌면 여러 문장을 한 번에 고릅니다."
                : "단어를 터치하거나, 첫 단어에서 끝 단어까지 끌어서 고르세요."}
      </Text>

      {/* 고른 문장 · 쪽 번호 · 저장 */}
      <View style={[styles.panel, { paddingBottom: Math.max(insets.bottom, 12) }]}>
        <View style={styles.panelHeader}>
          <Text style={styles.panelTitle}>고른 문장</Text>
          {editedByHand && selectedCount > 0 ? (
            <TouchableOpacity onPress={() => setText(composed)} accessibilityRole="button">
              <Text style={styles.resync}>선택한 문장으로 되돌리기</Text>
            </TouchableOpacity>
          ) : null}
        </View>
        <TextInput
          style={styles.textInput}
          value={text}
          onChangeText={setText}
          placeholder="사진에서 고른 문장이 여기에 담깁니다. 직접 고쳐 써도 됩니다."
          placeholderTextColor={colors.textMuted}
          multiline
          maxLength={5000}
          textAlignVertical="top"
          editable={phase === "ready" && !saving}
          accessibilityLabel="고른 문장"
        />
        <View style={styles.panelFooter}>
          <View style={styles.pageField}>
            <Text style={styles.pageLabel}>p.</Text>
            <TextInput
              style={styles.pageInput}
              value={page}
              onChangeText={(value) => setPage(value.replace(/[^0-9]/g, "").slice(0, 5))}
              placeholder="쪽"
              placeholderTextColor={colors.textMuted}
              keyboardType="number-pad"
              returnKeyType="done"
              editable={!saving}
              accessibilityLabel="쪽 번호"
            />
          </View>
          <TouchableOpacity
            style={[styles.saveButton, !canSave && styles.saveButtonDisabled]}
            onPress={save}
            disabled={!canSave}
            accessibilityRole="button"
            accessibilityLabel="기록 저장"
          >
            {saving ? <ActivityIndicator color="#FFF" /> : <Text style={styles.saveText}>저장</Text>}
          </TouchableOpacity>
        </View>
      </View>
    </KeyboardAvoidingView>
  );
}

type WordBlockProps = { left: number; top: number; width: number; height: number; selected: boolean };

/** 사진 위에 겹쳐 그리는 단어 하나의 반투명 블록 */
const WordBlock = React.memo(function WordBlock({ left, top, width, height, selected }: WordBlockProps) {
  return (
    <View
      pointerEvents="none"
      style={[styles.word, { left, top, width, height }, selected ? styles.wordSelected : styles.wordIdle]}
    />
  );
});

function SegmentButton({ label, active, onPress }: { label: string; active: boolean; onPress: () => void }) {
  return (
    <TouchableOpacity
      style={[styles.segmentButton, active && styles.segmentButtonActive]}
      onPress={onPress}
      accessibilityRole="button"
      accessibilityState={{ selected: active }}
    >
      <Text style={[styles.segmentText, active && styles.segmentTextActive]}>{label}</Text>
    </TouchableOpacity>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },

  toolbar: { flexDirection: "row", alignItems: "center", paddingHorizontal: 12, paddingVertical: 8, gap: 6 },
  toolbarSpacer: { flex: 1 },
  segment: { flexDirection: "row", backgroundColor: colors.border, borderRadius: 10, padding: 3 },
  segmentButton: { paddingHorizontal: 16, paddingVertical: 6, borderRadius: 8 },
  segmentButtonActive: { backgroundColor: colors.surface },
  segmentText: { fontSize: 13, fontWeight: "600", color: colors.primary },
  segmentTextActive: { color: colors.text },
  tool: { flexDirection: "row", alignItems: "center", gap: 4, paddingHorizontal: 8, paddingVertical: 6 },
  toolText: { fontSize: 13, color: colors.primaryDark, fontWeight: "600" },
  toolTextDisabled: { color: colors.textMuted },

  photoArea: { flex: 1, backgroundColor: "#2B2824", overflow: "hidden" },
  fitCenter: { flex: 1, alignItems: "center", justifyContent: "center" },
  zoomScroll: { flex: 1 },
  word: { position: "absolute", borderRadius: 2 },
  wordIdle: { backgroundColor: colors.wordIdle },
  wordSelected: { backgroundColor: colors.highlight },

  overlay: {
    ...StyleSheet.absoluteFillObject,
    backgroundColor: "rgba(0, 0, 0, 0.55)",
    alignItems: "center",
    justifyContent: "center",
    paddingHorizontal: 32,
    gap: 10,
  },
  overlayTitle: { color: "#FFF", fontSize: 16, fontWeight: "700" },
  overlayText: { color: "rgba(255, 255, 255, 0.85)", fontSize: 14, textAlign: "center", lineHeight: 20 },
  retryButton: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    marginTop: 6,
    backgroundColor: colors.primary,
    paddingHorizontal: 18,
    paddingVertical: 10,
    borderRadius: 20,
  },
  retryText: { color: "#FFF", fontWeight: "700", fontSize: 14 },

  hint: { fontSize: 12, color: colors.textSecondary, textAlign: "center", paddingHorizontal: 16, paddingVertical: 8 },

  panel: {
    backgroundColor: colors.surface,
    borderTopWidth: 1,
    borderTopColor: colors.border,
    paddingHorizontal: 16,
    paddingTop: 12,
    gap: 8,
  },
  panelHeader: { flexDirection: "row", alignItems: "center", justifyContent: "space-between" },
  panelTitle: { fontSize: 13, fontWeight: "700", color: colors.primaryDark },
  resync: { fontSize: 12, color: colors.primary, textDecorationLine: "underline" },
  textInput: {
    minHeight: 72,
    maxHeight: 132,
    fontFamily: fonts.serif,
    fontSize: 16,
    lineHeight: 25,
    color: colors.text,
    backgroundColor: colors.background,
    borderRadius: 10,
    paddingHorizontal: 12,
    paddingVertical: 10,
  },
  panelFooter: { flexDirection: "row", alignItems: "center", gap: 12 },
  pageField: {
    flexDirection: "row",
    alignItems: "center",
    backgroundColor: colors.background,
    borderRadius: 10,
    paddingHorizontal: 12,
    height: 46,
    width: 110,
  },
  pageLabel: { fontSize: 15, color: colors.textSecondary, marginRight: 4 },
  pageInput: { flex: 1, minWidth: 0, fontSize: 15, color: colors.text, paddingVertical: 0 },
  saveButton: {
    flex: 1,
    height: 46,
    borderRadius: 10,
    backgroundColor: colors.primary,
    alignItems: "center",
    justifyContent: "center",
  },
  saveButtonDisabled: { opacity: 0.45 },
  saveText: { color: "#FFF", fontSize: 16, fontWeight: "700" },
});
