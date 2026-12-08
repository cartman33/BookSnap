import React from "react";
import { ActivityIndicator, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { DefaultTheme, NavigationContainer, useNavigation } from "@react-navigation/native";
import { createBottomTabNavigator } from "@react-navigation/bottom-tabs";
import { createNativeStackNavigator } from "@react-navigation/native-stack";
import { SafeAreaProvider } from "react-native-safe-area-context";
import { useFonts } from "expo-font";
import { NanumMyeongjo_400Regular } from "@expo-google-fonts/nanum-myeongjo/400Regular";
import { Library, Calendar as CalendarIcon, Search, User } from "lucide-react-native";

import { AuthProvider, useAuth } from "./src/auth/AuthContext";
import type { RootStackParamList, TabParamList } from "./src/navigation/types";
import { colors, fonts } from "./src/theme";

// 화면 컴포넌트 임포트
import LoginScreen from "./src/screens/LoginScreen";
import LibraryScreen from "./src/screens/LibraryScreen";
import BookSearchScreen from "./src/screens/BookSearchScreen";
import BookDetailScreen from "./src/screens/BookDetailScreen";
import CaptureScreen from "./src/screens/CaptureScreen";
import SentencePickerScreen from "./src/screens/SentencePickerScreen";
import RecordEditScreen from "./src/screens/RecordEditScreen";
import RecordSearchScreen from "./src/screens/RecordSearchScreen";
import CalendarScreen from "./src/screens/CalendarScreen";
import MyPageScreen from "./src/screens/MyPageScreen";

const Tab = createBottomTabNavigator<TabParamList>();
const Stack = createNativeStackNavigator<RootStackParamList>();

const navigationTheme = {
  ...DefaultTheme,
  colors: {
    ...DefaultTheme.colors,
    primary: colors.primary,
    background: colors.background,
    card: colors.background,
    text: colors.text,
    border: colors.border,
  },
};

const TAB_ICONS = {
  LibraryTab: Library,
  CalendarTab: CalendarIcon,
  MyPageTab: User,
} as const;

/** 서재 탭 머리말의 '문장 검색' 버튼 */
function SearchHeaderButton() {
  const navigation = useNavigation();
  return (
    <TouchableOpacity
      style={styles.headerButton}
      onPress={() => navigation.navigate("RecordSearch")}
      accessibilityRole="button"
      accessibilityLabel="모은 문장 검색"
    >
      <Search color={colors.primaryDark} size={22} />
    </TouchableOpacity>
  );
}

/**
 * 메인 탭 네비게이션
 */
function MainTabs() {
  return (
    <Tab.Navigator
      screenOptions={({ route }) => ({
        tabBarIcon: ({ color, size }) => {
          const Icon = TAB_ICONS[route.name];
          return <Icon color={color} size={size} />;
        },
        tabBarActiveTintColor: "#8E806A",
        tabBarInactiveTintColor: "#999",
        tabBarStyle: { backgroundColor: "#FFF", borderTopColor: "#EEE" },
        headerStyle: { backgroundColor: "#FAF7F2", elevation: 0, shadowOpacity: 0 },
        headerTitleStyle: { fontWeight: "700", color: "#1F1F1F" },
      })}
    >
      <Tab.Screen
        name="LibraryTab"
        component={LibraryScreen}
        options={{ title: "내 서재", headerRight: () => <SearchHeaderButton /> }}
      />
      <Tab.Screen
        name="CalendarTab"
        component={CalendarScreen}
        options={{ title: "캘린더" }}
      />
      <Tab.Screen
        name="MyPageTab"
        component={MyPageScreen}
        options={{ title: "내 정보" }}
      />
    </Tab.Navigator>
  );
}

/** 글꼴을 불러오거나 저장된 로그인 정보를 확인하는 동안 보여주는 화면 */
function Splash() {
  return (
    <View style={styles.splash}>
      <Text style={styles.splashTitle}>BookSnap</Text>
      <ActivityIndicator color={colors.primary} />
    </View>
  );
}

function Root({ fontsReady }: { fontsReady: boolean }) {
  const { status } = useAuth();

  if (!fontsReady || status === "loading") {
    return <Splash />;
  }

  if (status === "signedOut") {
    return <LoginScreen />;
  }

  return (
    <NavigationContainer theme={navigationTheme}>
      <Stack.Navigator
        screenOptions={{
          headerStyle: { backgroundColor: colors.background },
          headerTintColor: colors.text,
          headerTitleStyle: { fontWeight: "700" },
          headerShadowVisible: false,
          headerBackButtonDisplayMode: "minimal",
          contentStyle: { backgroundColor: colors.background },
        }}
      >
        <Stack.Screen
          name="Main"
          component={MainTabs}
          // title은 화면에 보이지 않지만, 다음 화면의 뒤로 가기 버튼을 화면 낭독기가 읽을 때 쓰입니다.
          options={{ headerShown: false, title: "홈" }}
        />
        <Stack.Screen
          name="BookSearch"
          component={BookSearchScreen}
          options={{ title: "도서 검색" }}
        />
        <Stack.Screen
          name="BookDetail"
          component={BookDetailScreen}
          options={({ route }) => ({ title: route.params.title })}
        />
        <Stack.Screen
          name="Capture"
          component={CaptureScreen}
          options={{ headerShown: false, animation: "slide_from_bottom" }}
        />
        <Stack.Screen
          name="SentencePicker"
          component={SentencePickerScreen}
          options={{ title: "문장 고르기" }}
        />
        <Stack.Screen
          name="RecordEdit"
          component={RecordEditScreen}
          options={{ title: "기록 수정" }}
        />
        <Stack.Screen
          name="RecordSearch"
          component={RecordSearchScreen}
          options={{ title: "문장 검색" }}
        />
      </Stack.Navigator>
    </NavigationContainer>
  );
}

/**
 * 앱 메인 엔트리 포인트
 */
export default function App() {
  // 문장에 쓰는 명조체. 불러오지 못해도(fontError) 기본 글꼴로 계속 진행합니다.
  const [fontsLoaded, fontError] = useFonts({ [fonts.serif]: NanumMyeongjo_400Regular });

  return (
    <SafeAreaProvider>
      <AuthProvider>
        <Root fontsReady={fontsLoaded || fontError !== null} />
      </AuthProvider>
    </SafeAreaProvider>
  );
}

const styles = StyleSheet.create({
  splash: { flex: 1, alignItems: "center", justifyContent: "center", backgroundColor: colors.background, gap: 20 },
  splashTitle: { fontSize: 34, fontWeight: "800", color: colors.primary },
  headerButton: { paddingHorizontal: 16, paddingVertical: 6 },
});
