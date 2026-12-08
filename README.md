# BookSnap

> 책 페이지를 촬영해 마음에 든 문장을 모으는 독서 기록 앱
>
> 4단계 계획(인증 → 서재 → 촬영·OCR → 피드·캘린더)을 모두 구현했습니다.

## 소개

책을 읽다 남기고 싶은 문장이 나오면 사진으로 찍어 두지만, 정작 다시 찾아보지는 않게 됩니다. 타이핑하기는 번거롭고 사진은 검색이 안 되기 때문입니다.

BookSnap은 페이지를 촬영하면 OCR로 글자를 인식하고, 사진 위에서 원하는 문장을 터치해 골라 책별 · 날짜별로 모아 두는 앱입니다. 모아 둔 문장은 검색할 수 있습니다.

| 항목 | 내용 |
|:---|:---|
| 기간 | 2026.06 ~ |
| 형태 | 개인 프로젝트 |
| 플랫폼 | 모바일 (React Native / Expo) |

## 진행 상황

| 단계 | 내용 | 상태 |
|:---:|:---|:---:|
| 1 | Spring Boot · Spring Security 설정, MySQL Docker Compose, 이메일 회원가입 · 로그인, JWT 발급 | ✅ 완료 |
| 2 | 카카오 도서 검색 프록시, 내 서재 등록 · 조회, Expo 앱 로그인 · 도서 검색 · 서재 화면 | ✅ 완료 |
| 3 | 카메라 촬영, AWS S3 이미지 업로드, Google Cloud Vision OCR, 사진 위 문장 선택 UI | ✅ 구현 |
| 4 | 독서 기록 저장 · 조회, 책별 피드, 캘린더 뷰 | ✅ 구현 |
| + | 토큰 갱신 · 자동 로그인, 마이페이지, 문장 검색, 서재 상태 변경 · 삭제, 테스트 · CI | ✅ 구현 |

> S3와 Google Vision 연동은 아직 실제 계정으로 호출해 보지 않았습니다. 기본 설정은 계정이 필요 없는 `local` 저장소와 `mock` OCR이므로, 실제 서비스에 쓰기 전에 키를 넣고 한 번 확인해 주세요. ([저장소와 OCR 고르기](#저장소와-ocr-고르기))

## 구현된 기능

- **회원가입 · 로그인**: 이메일과 비밀번호로 가입하고, 비밀번호는 BCrypt 해시로 저장합니다.
- **JWT 인증**: 로그인하면 Access · Refresh 토큰을 발급합니다. `/api/auth/**`를 제외한 API는 `Authorization: Bearer` 헤더의 Access Token을 필터에서 검증하고, 토큰이 없거나 만료되면 401로 응답합니다.
- **로그인 유지**: 앱은 토큰을 기기의 보안 저장소(Keychain / Keystore)에 보관해 다시 켜도 로그인이 유지됩니다. Access Token이 만료되면 Refresh Token으로 자동 갱신한 뒤 실패한 요청을 다시 보냅니다.
- **도서 검색 프록시**: 앱이 카카오 도서 검색 API를 직접 호출하지 않고 백엔드(`/api/books/search`)를 거칩니다. 카카오 REST API 키가 앱에 노출되지 않습니다.
- **내 서재**: 검색한 책을 고르면 `books` 테이블에 없을 때만 저장하고 `user_books`에 연결합니다. 읽는 중 / 완독 상태를 바꾸거나 서재에서 지울 수 있습니다.
- **촬영 · OCR**: 서재의 책에서 '기록 추가'를 누르면 카메라가 열립니다. 찍은 사진(또는 앨범에서 고른 사진)을 백엔드로 보내면, 저장소에 올리는 동시에 OCR을 돌려 글자와 좌표를 돌려줍니다.
- **사진 위 문장 선택**: OCR이 찾은 단어를 사진 위에 반투명 블록으로 겹쳐 보여줍니다. 터치하면 문장이 통째로 골라지고, 끌면 범위로 골라지며, 고른 문장은 아래 입력창에 자동으로 이어 붙습니다. 입력창에서 직접 고칠 수 있습니다.
- **도서별 피드**: 책마다 남긴 기록(쪽 번호, 사진, 문장)을 최신순으로 보여줍니다. 복사 · 공유 · 수정 · 삭제를 지원합니다.
- **캘린더**: 기록을 남긴 날짜에 책갈피 마커를 표시하고, 날짜를 누르면 그날의 기록을 보여줍니다. 날짜는 사용자의 시간대 기준으로 나눕니다.
- **문장 검색 · 마이페이지**: 모아 둔 문장을 단어로 찾고, 내 정보와 독서 통계를 확인합니다.

## 기술 스택

| 영역 | 기술 |
|:---|:---|
| Frontend | TypeScript, React Native 0.81, Expo 54, React Navigation 7, Axios, expo-camera, react-native-calendars |
| Backend | Java 17, Spring Boot 3.4, Spring Security, Spring Data JPA, JWT(jjwt), WebClient, AWS SDK v2, Maven |
| Database | MySQL 8.0 |
| Infra | Docker Compose, GitHub Actions(CI) |
| External API | Kakao 도서 검색 API, Google Cloud Vision API(OCR), AWS S3 |
| 예정 | AWS EC2 배포 |

## API

`/api/auth/**`를 제외한 모든 API는 `Authorization: Bearer {accessToken}` 헤더가 필요합니다. 에러 응답의 본문은 `{"message": "..."}` 형태입니다.

| 메서드 | 경로 | 설명 |
|:---:|:---|:---|
| POST | `/api/auth/signup` | 회원가입 |
| POST | `/api/auth/login` | 로그인, 토큰 발급 |
| POST | `/api/auth/refresh` | Refresh Token으로 토큰 재발급 |
| GET · PATCH | `/api/users/me` | 내 정보 · 통계 조회, 닉네임 변경 |
| GET | `/api/books/search?query=` | 도서 검색 (카카오 API 프록시) |
| POST · GET | `/api/books/library` | 내 서재에 책 추가, 서재 조회 |
| GET · PATCH · DELETE | `/api/books/library/{userBookId}` | 서재 도서 조회, 읽기 상태 변경, 삭제(기록 포함) |
| POST | `/api/scans` | 페이지 사진 업로드 + OCR (`multipart/form-data`, 필드 `image`) |
| DELETE | `/api/scans?imageKey=` | 기록으로 저장하지 않은 사진 삭제 |
| POST | `/api/records` | 기록 저장 |
| GET | `/api/records?userBookId=&page=&size=` | 피드 (최신순). `userBookId`를 주면 도서별 피드 |
| GET | `/api/records/calendar?year=&month=&tz=` | 월간 조회: 기록을 남긴 날짜와 개수 |
| GET | `/api/records/daily?date=&tz=` | 일간 조회: 해당 날짜의 기록 |
| GET | `/api/records/search?q=` | 문장 검색 |
| GET · PUT · DELETE | `/api/records/{recordId}` | 기록 조회, 수정, 삭제 |

`POST /api/scans` 응답의 `words[].box`는 사진 크기에 대한 비율(0~1) 좌표입니다. 앱은 화면에 그린 사진 크기를 곱해서 블록을 배치합니다.

## 데이터 모델

| 테이블 | 설명 |
|:---|:---|
| `users` | 이메일, 비밀번호 해시, 닉네임 |
| `books` | ISBN을 기본 키로 하는 도서 메타데이터 (제목, 저자, 표지, 출판사). 카카오가 `ISBN10 ISBN13` 형태로 주는 값은 ISBN-13으로 정리해 저장 |
| `user_books` | 사용자와 도서를 잇는 내 서재. 읽는 중 / 완독 상태 |
| `records` | 독서 기록 (페이지, 사진, 추출 문장). `image_url` 컬럼에는 전체 URL이 아니라 저장소 객체 키를 넣고, 조회할 때 만료 시간이 있는 URL로 바꿔 내려줍니다 |

## 시작하기

### 준비물

- JDK 17, Maven
- Node.js, npm
- Docker
- Kakao Developers REST API 키
- (선택) AWS S3 버킷, Google Cloud Vision API 키

### 1. 환경 변수

```bash
cp .env.example .env
cp frontend/.env.example frontend/.env
```

`.env`에서 `JWT_SECRET`, `KAKAO_CLIENT_ID` 등을 채웁니다. 기본값으로 MySQL은 3307, 백엔드는 9090 포트를 씁니다. 백엔드는 실행할 때 이 `.env` 파일을 직접 읽습니다. (같은 이름의 OS 환경 변수가 있으면 그쪽이 우선합니다.)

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

### 저장소와 OCR 고르기

기본 설정으로는 AWS · Google 계정 없이 전체 흐름(촬영 → 문장 선택 → 저장 → 피드)을 돌려 볼 수 있습니다.

| 환경 변수 | 값 | 동작 |
|:---|:---|:---|
| `STORAGE_TYPE` | `local` (기본) | 사진을 서버 디스크(`backend/data/images`)에 저장하고, 서명이 붙은 URL로 내려줍니다 |
| | `s3` | AWS S3 버킷에 저장합니다. `AWS_S3_BUCKET`, `AWS_REGION`과 자격 증명(`AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` 또는 EC2 인스턴스 역할)이 필요합니다. 버킷은 비공개로 두면 되고, 조회할 때 presigned URL을 만들어 줍니다 |
| `OCR_PROVIDER` | `mock` (기본) | 어떤 사진이든 예시 문장을 돌려줍니다. 화면 흐름 확인용입니다 |
| | `google` | Google Cloud Vision API로 실제 글자를 인식합니다. `GOOGLE_VISION_API_KEY`가 필요합니다 |

## 테스트

```bash
cd backend && mvn test          # 단위 테스트 + API 통합 테스트 (인메모리 H2, 외부 서비스 불필요)
cd frontend && npm test         # 문장 선택 로직 등 단위 테스트
cd frontend && npm run typecheck
```

`main`에 푸시하거나 PR을 열면 GitHub Actions가 위 세 가지를 실행합니다.

## 폴더 구조

```text
.
├── backend/
│   └── src/
│       ├── main/java/com/booksnap/
│       │   ├── auth/      # 회원가입 · 로그인 · 토큰 갱신, JWT 발급과 검증 필터, 보안 설정
│       │   ├── book/      # 도서 검색 프록시, 내 서재
│       │   ├── scan/      # 페이지 사진 업로드 + OCR API
│       │   ├── ocr/       # OCR 클라이언트 (Google Vision, mock)
│       │   ├── storage/   # 이미지 저장소 (S3, 로컬 디스크)
│       │   ├── image/     # 업로드 이미지 형식 · 크기 검사
│       │   ├── record/    # 독서 기록 CRUD, 피드 · 캘린더 · 검색
│       │   ├── user/      # 사용자 엔티티, 내 정보
│       │   └── common/    # 전역 예외 처리, 공통 응답
│       └── test/          # 단위 테스트, API 통합 테스트
├── frontend/
│   ├── App.tsx            # 내비게이션 구성
│   └── src/
│       ├── api/           # Axios 클라이언트(토큰 자동 갱신), API 함수와 타입
│       ├── auth/          # 로그인 상태, 토큰 보관
│       ├── features/scan/ # 문장 선택 로직, 업로드용 이미지 다듬기
│       ├── components/    # 기록 카드, 책 표지 등
│       └── screens/       # Login, Library, BookSearch, BookDetail, Capture, SentencePicker, Calendar, MyPage ...
├── docker-compose.yml     # MySQL 8.0
└── BookSnap SRS.md        # 요구사항 명세서
```

## 문서

- [요구사항 명세서 (SRS)](BookSnap%20SRS.md) : 전체 기능 요구사항, DB 스키마, 단계별 구현 계획
