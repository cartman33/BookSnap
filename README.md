# BookSnap

> 책 페이지를 촬영해 마음에 든 문장을 모으는 독서 기록 앱
>
> 🚧 **개발 중** : 4단계 계획 중 2단계(인증, 도서 검색, 내 서재)까지 구현했습니다.

## 소개

책을 읽다 남기고 싶은 문장이 나오면 사진으로 찍어 두지만, 정작 다시 찾아보지는 않게 됩니다. 타이핑하기는 번거롭고 사진은 검색이 안 되기 때문입니다.

BookSnap은 페이지를 촬영하면 OCR로 글자를 인식하고, 사진 위에서 원하는 문장을 터치해 골라 책별 · 날짜별로 모아 두는 앱을 목표로 합니다.

| 항목 | 내용 |
|:---|:---|
| 기간 | 2026.06 ~ (개발 중) |
| 형태 | 개인 프로젝트 |
| 플랫폼 | 모바일 (React Native / Expo) |

## 진행 상황

| 단계 | 내용 | 상태 |
|:---:|:---|:---:|
| 1 | Spring Boot · Spring Security 설정, MySQL Docker Compose, 이메일 회원가입 · 로그인, JWT 발급 | ✅ 완료 |
| 2 | 카카오 도서 검색 프록시, 내 서재 등록 · 조회, Expo 앱 로그인 · 도서 검색 · 서재 화면 | ✅ 완료 |
| 3 | 카메라 촬영, AWS S3 이미지 업로드, Google Cloud Vision OCR, 사진 위 문장 선택 UI | ⏳ 예정 |
| 4 | 독서 기록 저장 · 조회, 책별 피드, 캘린더 뷰 | ⏳ 예정 |

## 구현된 기능

- **회원가입 · 로그인**: 이메일과 비밀번호로 가입하고, 비밀번호는 BCrypt 해시로 저장합니다.
- **JWT 인증**: 로그인하면 Access · Refresh 토큰을 발급합니다. `/api/auth/**`를 제외한 API는 `Authorization: Bearer` 헤더의 Access Token을 필터에서 검증합니다.
- **도서 검색 프록시**: 앱이 카카오 도서 검색 API를 직접 호출하지 않고 백엔드(`/api/books/search`)를 거칩니다. 카카오 REST API 키가 앱에 노출되지 않습니다.
- **내 서재**: 검색한 책을 고르면 `books` 테이블에 없을 때만 저장하고 `user_books`에 연결합니다.
- **앱 화면**: 로그인, 도서 검색, 내 서재. 하단 탭 내비게이션(서재 · 캘린더 · 마이페이지) 구조를 잡았고, 캘린더와 마이페이지는 다음 단계에서 채웁니다.

## 기술 스택

| 영역 | 기술 |
|:---|:---|
| Frontend | TypeScript, React Native 0.81, Expo 54, React Navigation 7, Axios |
| Backend | Java 17, Spring Boot 3.4, Spring Security, Spring Data JPA, JWT(jjwt), WebClient, Maven |
| Database | MySQL 8.0 |
| Infra | Docker Compose |
| External API | Kakao 도서 검색 API |
| 예정 | Google Cloud Vision API(OCR), AWS S3, AWS EC2 |

## API

| 메서드 | 경로 | 설명 | 인증 |
|:---:|:---|:---|:---:|
| POST | `/api/auth/signup` | 회원가입 | |
| POST | `/api/auth/login` | 로그인, 토큰 발급 | |
| GET | `/api/books/search` | 도서 검색 (카카오 API 프록시) | ✓ |
| POST | `/api/books/library` | 내 서재에 책 추가 | ✓ |
| GET | `/api/books/library` | 내 서재 조회 | ✓ |

## 데이터 모델

| 테이블 | 설명 |
|:---|:---|
| `users` | 이메일, 비밀번호 해시, 닉네임 |
| `books` | ISBN을 기본 키로 하는 도서 메타데이터 (제목, 저자, 표지, 출판사) |
| `user_books` | 사용자와 도서를 잇는 내 서재. 읽는 중 / 완독 상태 |
| `records` | 독서 기록 (페이지, 이미지 주소, 추출 문장). 엔티티만 정의했고 API는 다음 단계에서 구현 |

## 시작하기

### 준비물

- JDK 17, Maven
- Node.js, npm
- Docker
- Kakao Developers REST API 키

### 1. 환경 변수

```bash
cp .env.example .env
cp frontend/.env.example frontend/.env
```

`.env`에서 `JWT_SECRET`, `KAKAO_CLIENT_ID` 등을 채웁니다. 기본값으로 MySQL은 3307, 백엔드는 9090 포트를 씁니다.

### 2. 데이터베이스

```bash
docker compose up -d
```

### 3. Backend

```bash
cd backend
mvn spring-boot:run
```

### 4. Frontend

```bash
cd frontend
npm install
npx expo start
```

Android 에뮬레이터나 실제 기기에서 실행할 때는 `frontend/.env`의 `EXPO_PUBLIC_API_BASE_URL`을 환경에 맞게 바꿉니다. 예시는 `frontend/.env.example`에 있습니다.

## 폴더 구조

```text
.
├── backend/
│   └── src/main/java/com/booksnap/
│       ├── auth/      # 회원가입 · 로그인, JWT 발급과 검증 필터, 보안 설정
│       ├── book/      # 도서 검색 프록시, 내 서재
│       ├── record/    # 독서 기록 엔티티
│       ├── user/      # 사용자 엔티티
│       └── common/    # 전역 예외 처리
├── frontend/
│   ├── App.tsx        # 내비게이션 구성
│   └── src/
│       ├── api/       # Axios 클라이언트
│       └── screens/   # Login, BookSearch, Library
├── docker-compose.yml # MySQL 8.0
└── BookSnap SRS.md    # 요구사항 명세서
```

## 문서

- [요구사항 명세서 (SRS)](BookSnap%20SRS.md) : 전체 기능 요구사항, DB 스키마, 단계별 구현 계획
