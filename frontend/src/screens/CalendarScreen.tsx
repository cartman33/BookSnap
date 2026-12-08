import React, { useCallback, useMemo, useRef, useState } from "react";
import { ActivityIndicator, FlatList, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { useFocusEffect } from "@react-navigation/native";
import { Calendar, CalendarProps, DateData, LocaleConfig } from "react-native-calendars";
import { Bookmark, ChevronLeft, ChevronRight } from "lucide-react-native";

import { getErrorMessage } from "../api/client";
import { deleteRecord, fetchCalendarMonth, fetchDailyRecords } from "../api/records";
import type { RecordItem } from "../api/types";
import EmptyState from "../components/EmptyState";
import RecordCard from "../components/RecordCard";
import type { TabScreenProps } from "../navigation/types";
import { cardShadow, colors } from "../theme";
import { deviceTimeZone, formatDayLabel, parseDateKey, todayKey } from "../utils/date";
import { confirm, notify } from "../utils/dialogs";

// 캘린더의 월·요일 이름을 한국어로 표시합니다.
LocaleConfig.locales.ko = {
  monthNames: ["1월", "2월", "3월", "4월", "5월", "6월", "7월", "8월", "9월", "10월", "11월", "12월"],
  monthNamesShort: ["1월", "2월", "3월", "4월", "5월", "6월", "7월", "8월", "9월", "10월", "11월", "12월"],
  dayNames: ["일요일", "월요일", "화요일", "수요일", "목요일", "금요일", "토요일"],
  dayNamesShort: ["일", "월", "화", "수", "목", "금", "토"],
  today: "오늘",
};
LocaleConfig.defaultLocale = "ko";

type DayCellProps = React.ComponentProps<NonNullable<CalendarProps["dayComponent"]>>;
/** 날짜 칸에 넘기는 표시 정보. count는 이 화면에서 덧붙인 값입니다. (그날의 기록 수) */
type DayMarking = { selected?: boolean; count?: number };

/**
 * 캘린더의 날짜 한 칸. 기록을 남긴 날에는 책갈피를 꽂아 둡니다.
 */
function DayCell({ date, state, marking, onPress }: DayCellProps) {
  const { selected = false, count = 0 } = (marking ?? {}) as DayMarking;
  const isToday = state === "today";
  const isOtherMonth = state === "disabled";

  return (
    <TouchableOpacity
      style={styles.day}
      onPress={() => onPress?.(date)}
      accessibilityRole="button"
      accessibilityLabel={date ? `${date.month}월 ${date.day}일${count > 0 ? `, 기록 ${count}개` : ""}` : undefined}
      accessibilityState={{ selected }}
    >
      <View style={[styles.dayCircle, selected && styles.dayCircleSelected]}>
        <Text
          style={[
            styles.dayText,
            isOtherMonth && styles.dayTextOtherMonth,
            isToday && styles.dayTextToday,
            selected && styles.dayTextSelected,
          ]}
        >
          {date?.day}
        </Text>
      </View>
      <View style={styles.dayMarker}>
        {count > 0 ? (
          <>
            <Bookmark color={colors.primary} fill={colors.primary} size={12} />
            {count > 1 ? <Text style={styles.dayCount}>{count}</Text> : null}
          </>
        ) : null}
      </View>
    </TouchableOpacity>
  );
}

/**
 * 캘린더 화면 (SRS 4.4)
 * 기록을 남긴 날짜에 책갈피 마커를 표시하고, 날짜를 누르면 그날의 기록을 보여줍니다.
 */
export default function CalendarScreen({ navigation }: TabScreenProps<"CalendarTab">) {
  const timeZone = useMemo(() => deviceTimeZone(), []);
  const [selectedDate, setSelectedDate] = useState(todayKey);
  const [month, setMonth] = useState(() => {
    const { year, month: monthOfYear } = parseDateKey(todayKey());
    return { year, month: monthOfYear };
  });

  /** 날짜(yyyy-MM-dd) → 그날의 기록 수 */
  const [counts, setCounts] = useState<Record<string, number>>({});
  const [records, setRecords] = useState<RecordItem[]>([]);
  const [loadingDay, setLoadingDay] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // 달이나 날짜를 빠르게 바꾸면 응답이 뒤섞여 도착할 수 있으므로, 가장 마지막 요청의 결과만 반영합니다.
  const monthRequest = useRef(0);
  const dayRequest = useRef(0);

  const loadMonth = useCallback(
    async (year: number, monthOfYear: number) => {
      const request = ++monthRequest.current;
      try {
        const data = await fetchCalendarMonth(year, monthOfYear, timeZone);
        if (request !== monthRequest.current) return;
        setCounts(Object.fromEntries(data.days.map((day) => [day.date, day.count])));
        setError(null);
      } catch (e) {
        if (request !== monthRequest.current) return;
        setError(getErrorMessage(e, "캘린더를 불러오지 못했습니다."));
      }
    },
    [timeZone],
  );

  const loadDay = useCallback(
    async (date: string) => {
      const request = ++dayRequest.current;
      setLoadingDay(true);
      try {
        const data = await fetchDailyRecords(date, timeZone);
        if (request !== dayRequest.current) return;
        setRecords(data);
        setError(null);
      } catch (e) {
        if (request !== dayRequest.current) return;
        setRecords([]);
        setError(getErrorMessage(e, "기록을 불러오지 못했습니다."));
      } finally {
        if (request === dayRequest.current) setLoadingDay(false);
      }
    },
    [timeZone],
  );

  // 탭에 들어올 때마다, 그리고 달·날짜가 바뀔 때마다 다시 불러옵니다.
  useFocusEffect(
    useCallback(() => {
      void loadMonth(month.year, month.month);
    }, [loadMonth, month]),
  );
  useFocusEffect(
    useCallback(() => {
      void loadDay(selectedDate);
    }, [loadDay, selectedDate]),
  );

  const markedDates = useMemo(() => {
    const marks: Record<string, DayMarking> = {};
    for (const [date, count] of Object.entries(counts)) marks[date] = { count };
    marks[selectedDate] = { ...marks[selectedDate], selected: true };
    return marks as CalendarProps["markedDates"];
  }, [counts, selectedDate]);

  const monthTotal = useMemo(() => Object.values(counts).reduce((sum, count) => sum + count, 0), [counts]);
  const monthDays = Object.keys(counts).length;

  const onDayPress = useCallback((day: DateData) => setSelectedDate(day.dateString), []);
  const onMonthChange = useCallback((day: DateData) => setMonth({ year: day.year, month: day.month }), []);

  const removeRecord = useCallback(
    async (record: RecordItem) => {
      const ok = await confirm("이 기록을 삭제할까요?", "삭제한 기록과 사진은 되돌릴 수 없습니다.", {
        confirmText: "삭제",
        destructive: true,
      });
      if (!ok) return;
      try {
        await deleteRecord(record.id);
        setRecords((previous) => previous.filter((item) => item.id !== record.id));
        void loadMonth(month.year, month.month); // 마커의 개수도 맞춥니다.
      } catch (e) {
        notify("삭제하지 못했습니다", getErrorMessage(e));
      }
    },
    [loadMonth, month],
  );

  const editRecord = useCallback((record: RecordItem) => navigation.navigate("RecordEdit", { record }), [navigation]);
  const openBook = useCallback(
    (record: RecordItem) =>
      navigation.navigate("BookDetail", { userBookId: record.userBookId, title: record.book.title }),
    [navigation],
  );

  const header = (
    <View>
      <View style={styles.calendarCard}>
        <Calendar
          current={selectedDate}
          dayComponent={DayCell}
          markedDates={markedDates}
          onDayPress={onDayPress}
          onMonthChange={onMonthChange}
          monthFormat="yyyy년 M월"
          enableSwipeMonths
          renderArrow={(direction) =>
            direction === "left" ? (
              <ChevronLeft color={colors.primary} size={22} />
            ) : (
              <ChevronRight color={colors.primary} size={22} />
            )
          }
          theme={{
            calendarBackground: colors.surface,
            monthTextColor: colors.text,
            textMonthFontSize: 17,
            textMonthFontWeight: "700",
            textSectionTitleColor: colors.textMuted,
            textDayHeaderFontSize: 12,
            weekVerticalMargin: 2,
          }}
        />
        <Text style={styles.monthSummary}>
          {monthDays > 0
            ? `${month.month}월에는 ${monthDays}일 동안 문장 ${monthTotal}개를 모았습니다`
            : `${month.month}월에는 아직 기록이 없습니다`}
        </Text>
      </View>

      <View style={styles.dayHeader}>
        <Text style={styles.dayTitle}>{formatDayLabel(selectedDate)}</Text>
        {loadingDay ? (
          <ActivityIndicator color={colors.primary} size="small" />
        ) : (
          <Text style={styles.dayCountLabel}>{records.length > 0 ? `문장 ${records.length}개` : ""}</Text>
        )}
      </View>
      {error ? <Text style={styles.error}>{error}</Text> : null}
    </View>
  );

  return (
    <FlatList
      style={styles.container}
      data={records}
      keyExtractor={(item) => String(item.id)}
      renderItem={({ item }) => (
        <RecordCard record={item} showBook onPressBook={openBook} onEdit={editRecord} onDelete={removeRecord} />
      )}
      ListHeaderComponent={header}
      ListEmptyComponent={
        loadingDay || error ? null : (
          <EmptyState
            icon={<Bookmark color={colors.border} size={30} />}
            title="이 날은 남긴 기록이 없습니다"
            description="책갈피가 꽂힌 날짜를 누르면 그날 모은 문장을 볼 수 있습니다."
          />
        )
      }
      contentContainerStyle={styles.content}
    />
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { paddingBottom: 32 },
  calendarCard: {
    backgroundColor: colors.surface,
    margin: 16,
    marginBottom: 8,
    borderRadius: 14,
    paddingVertical: 8,
    paddingHorizontal: 4,
    ...cardShadow,
  },
  monthSummary: { fontSize: 12, color: colors.textSecondary, textAlign: "center", paddingVertical: 10 },

  day: { width: 40, height: 50, alignItems: "center" },
  dayCircle: { width: 32, height: 32, borderRadius: 16, alignItems: "center", justifyContent: "center" },
  dayCircleSelected: { backgroundColor: colors.primary },
  dayText: { fontSize: 15, color: colors.text },
  dayTextOtherMonth: { color: "#CFC9BE" },
  dayTextToday: { color: colors.primary, fontWeight: "800" },
  dayTextSelected: { color: "#FFF", fontWeight: "700" },
  dayMarker: { height: 14, flexDirection: "row", alignItems: "center", gap: 1 },
  dayCount: { fontSize: 10, color: colors.primary, fontWeight: "700" },

  dayHeader: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingHorizontal: 20,
    paddingTop: 12,
    paddingBottom: 12,
  },
  dayTitle: { fontSize: 16, fontWeight: "700", color: colors.text },
  dayCountLabel: { fontSize: 13, color: colors.primary, fontWeight: "600" },
  error: { fontSize: 13, color: colors.danger, paddingHorizontal: 20, paddingBottom: 8 },
});
