package com.booksnap;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 실제 스프링 컨텍스트(보안 필터 포함)를 띄워 API를 처음부터 끝까지 호출해 보는 통합 테스트입니다.
 * DB는 인메모리 H2, 저장소는 임시 디렉터리, OCR은 mock 구현을 씁니다. (application-test.yml)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {

  private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;

  // ------------------------------------------------------------------ 인증

  @Test
  @DisplayName("토큰 없이 보호된 API를 부르면 401과 JSON 메시지로 응답한다")
  void rejectsRequestsWithoutToken() throws Exception {
    mockMvc
        .perform(get("/api/books/library"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").isNotEmpty());

    mockMvc
        .perform(get("/api/books/library").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("회원가입 → 로그인 → 토큰 갱신이 이어진다")
  void signupLoginAndRefresh() throws Exception {
    Account account = signup();

    // 같은 이메일로는 다시 가입할 수 없다
    mockMvc
        .perform(
            post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials(account.email()).put("nickname", "또가입").toString()))
        .andExpect(status().isBadRequest());

    // 로그인
    MvcResult login =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(credentials(account.email()).toString()))
            .andExpect(status().isOk())
            .andReturn();
    String refreshToken = json(login).get("refreshToken").asText();

    // Refresh Token으로 새 토큰을 받고, 그 토큰으로 API를 부른다
    MvcResult refreshed =
        mockMvc
            .perform(
                post("/api/auth/refresh")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.createObjectNode().put("refreshToken", refreshToken).toString()))
            .andExpect(status().isOk())
            .andReturn();
    String newAccessToken = json(refreshed).get("accessToken").asText();

    mockMvc
        .perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(newAccessToken)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value(account.email()))
        .andExpect(jsonPath("$.nickname").value("독서가"))
        .andExpect(jsonPath("$.stats.bookCount").value(0));

    // Access Token은 갱신에 쓸 수 없다
    mockMvc
        .perform(
            post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.createObjectNode().put("refreshToken", account.accessToken()).toString()))
        .andExpect(status().isUnauthorized());

    // Refresh Token은 API 호출에 쓸 수 없다
    mockMvc
        .perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(refreshToken)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("닉네임을 바꿀 수 있다")
  void updatesNickname() throws Exception {
    Account account = signup();

    mockMvc
        .perform(
            patch("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, bearer(account.accessToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.createObjectNode().put("nickname", "  밑줄 긋는 사람 ").toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.nickname").value("밑줄 긋는 사람"));

    mockMvc
        .perform(
            patch("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, bearer(account.accessToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.createObjectNode().put("nickname", " ").toString()))
        .andExpect(status().isBadRequest());
  }

  // ------------------------------------------------------------------ 서재

  @Test
  @DisplayName("서재: 추가(ISBN 정리) → 중복 거부 → 상태 변경 → 삭제")
  void libraryLifecycle() throws Exception {
    String token = signup().accessToken();

    // 카카오 API가 주는 "ISBN10 ISBN13" 형태(24자)도 ISBN-13으로 정리되어 저장된다
    long userBookId = addBook(token, "8972218081 9788972218081", "밑줄 긋는 독서");

    mockMvc
        .perform(get("/api/books/library").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].isbn").value("9788972218081"))
        .andExpect(jsonPath("$[0].status").value("READING"))
        .andExpect(jsonPath("$[0].recordCount").value(0));

    // 같은 책(ISBN-13만 보낸 경우 포함)은 다시 추가할 수 없다
    mockMvc
        .perform(
            post("/api/books/library")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(book("9788972218081", "밑줄 긋는 독서").toString()))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(
            patch("/api/books/library/{id}", userBookId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.createObjectNode().put("status", "COMPLETED").toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("COMPLETED"));

    mockMvc
        .perform(
            patch("/api/books/library/{id}", userBookId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.createObjectNode().put("status", "ABANDONED").toString()))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(jsonPath("$.stats.bookCount").value(1))
        .andExpect(jsonPath("$.stats.completedCount").value(1));

    mockMvc
        .perform(delete("/api/books/library/{id}", userBookId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(get("/api/books/library").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(jsonPath("$", hasSize(0)));
  }

  // ------------------------------------------------------------------ 스캔 → 기록 → 피드 → 캘린더

  @Test
  @DisplayName("사진 업로드 + OCR → 기록 저장 → 피드 · 캘린더 · 검색 조회 → 수정 → 삭제")
  void scanRecordFeedAndCalendarFlow() throws Exception {
    String token = signup().accessToken();
    long userBookId = addBook(token, "9788972218081", "밑줄 긋는 독서");

    // 1. 사진을 올리면 저장소 키, 이미지 URL, OCR 단어 좌표가 돌아온다
    JsonNode scan = scan(token, jpeg(320, 480));
    String imageKey = scan.get("imageKey").asText();
    String imageUrl = scan.get("imageUrl").asText();
    assertTrue(imageKey.startsWith("users/"), imageKey);
    assertEquals(320, scan.get("width").asInt());
    assertEquals(480, scan.get("height").asInt());
    assertTrue(scan.get("words").size() > 0);
    JsonNode firstWord = scan.get("words").get(0);
    assertFalse(firstWord.get("text").asText().isBlank());
    assertTrue(firstWord.get("box").get("width").asDouble() > 0);

    // 이미지 URL은 토큰 헤더 없이 열리지만, 서명을 고치면 거부된다
    mockMvc
        .perform(get(URI.create(imageUrl)))
        .andExpect(status().isOk())
        .andExpect(content().contentType(MediaType.IMAGE_JPEG));
    mockMvc
        .perform(get(URI.create(imageUrl.replaceAll("sig=[0-9a-f]+", "sig=" + "0".repeat(64)))))
        .andExpect(status().isForbidden());

    // 2. 선택한 문장을 기록으로 저장한다
    JsonNode record = createRecord(token, userBookId, imageKey, 42, "  좋은 문장은 100% 오래 남는다.  ");
    long recordId = record.get("id").asLong();
    assertEquals("좋은 문장은 100% 오래 남는다.", record.get("extractedText").asText());
    assertEquals(42, record.get("pageNumber").asInt());
    assertEquals(imageKey, record.get("imageKey").asText());
    assertEquals("밑줄 긋는 독서", record.get("book").get("title").asText());
    LocalDate recordDate = Instant.parse(record.get("createdAt").asText()).atZone(SEOUL).toLocalDate();

    // 이미 기록에 연결된 사진은 "버리기"를 호출해도 지워지지 않는다
    mockMvc
        .perform(
            delete("/api/scans").param("imageKey", imageKey).header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isNoContent());
    mockMvc.perform(get(URI.create(imageUrl))).andExpect(status().isOk());

    // 3. 도서별 피드와 서재의 기록 수
    mockMvc
        .perform(
            get("/api/records")
                .param("userBookId", String.valueOf(userBookId))
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.items[0].id").value(recordId))
        .andExpect(jsonPath("$.items[0].imageUrl", startsWith("http://localhost/files/users/")))
        .andExpect(jsonPath("$.hasNext").value(false));
    mockMvc
        .perform(get("/api/books/library/{id}", userBookId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(jsonPath("$.recordCount").value(1))
        .andExpect(jsonPath("$.lastRecordAt").isNotEmpty());

    // 4. 캘린더: 월간 마커와 일간 목록
    mockMvc
        .perform(
            get("/api/records/calendar")
                .param("year", String.valueOf(recordDate.getYear()))
                .param("month", String.valueOf(recordDate.getMonthValue()))
                .param("tz", "Asia/Seoul")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.days", hasSize(1)))
        .andExpect(jsonPath("$.days[0].date").value(recordDate.toString()))
        .andExpect(jsonPath("$.days[0].count").value(1));
    mockMvc
        .perform(
            get("/api/records/daily")
                .param("date", recordDate.toString())
                .param("tz", "Asia/Seoul")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].id").value(recordId));
    mockMvc
        .perform(
            get("/api/records/daily")
                .param("date", recordDate.minusDays(2).toString())
                .param("tz", "Asia/Seoul")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(jsonPath("$", hasSize(0)));
    mockMvc
        .perform(
            get("/api/records/calendar")
                .param("year", "2026")
                .param("month", "12")
                .param("tz", "Mars/Olympus")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isBadRequest());

    // 5. 문장 검색: 일부만 입력해도 찾고, %는 와일드카드가 아니라 글자로 취급한다
    mockMvc
        .perform(get("/api/records/search").param("q", "오래 남는").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", hasSize(1)));
    mockMvc
        .perform(get("/api/records/search").param("q", "100%").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(jsonPath("$.items", hasSize(1)));
    mockMvc
        .perform(get("/api/records/search").param("q", "남%다").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(jsonPath("$.items", hasSize(0)));
    mockMvc
        .perform(get("/api/records/search").param("q", "  ").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isBadRequest());

    // 6. 수정: 페이지 번호를 비우고 문장을 고친다
    ObjectNode update = objectMapper.createObjectNode();
    update.putNull("pageNumber");
    update.put("extractedText", "고친 문장");
    mockMvc
        .perform(
            put("/api/records/{id}", recordId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(update.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.extractedText").value("고친 문장"))
        .andExpect(jsonPath("$.pageNumber").isEmpty());
    mockMvc
        .perform(get("/api/records/{id}", recordId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(jsonPath("$.extractedText").value("고친 문장"));

    mockMvc
        .perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(jsonPath("$.stats.recordCount").value(1));

    // 7. 삭제: 기록이 사라지고, 사진 파일도 저장소에서 지워진다
    mockMvc
        .perform(delete("/api/records/{id}", recordId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isNoContent());
    mockMvc
        .perform(get("/api/records/{id}", recordId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isNotFound());
    mockMvc.perform(get(URI.create(imageUrl))).andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("저장하지 않고 버린 사진은 저장소에서 지운다")
  void discardsUnusedScan() throws Exception {
    String token = signup().accessToken();
    JsonNode scan = scan(token, jpeg(200, 300));
    String imageUrl = scan.get("imageUrl").asText();

    mockMvc.perform(get(URI.create(imageUrl))).andExpect(status().isOk());
    mockMvc
        .perform(
            delete("/api/scans")
                .param("imageKey", scan.get("imageKey").asText())
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isNoContent());
    mockMvc.perform(get(URI.create(imageUrl))).andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("서재에서 책을 지우면 그 책의 기록과 사진도 함께 지워진다")
  void removingBookDeletesItsRecords() throws Exception {
    String token = signup().accessToken();
    long userBookId = addBook(token, "9788972218081", "밑줄 긋는 독서");
    JsonNode scan = scan(token, jpeg(200, 300));
    String imageUrl = scan.get("imageUrl").asText();
    long recordId = createRecord(token, userBookId, scan.get("imageKey").asText(), null, "함께 지워질 문장").get("id").asLong();

    mockMvc
        .perform(delete("/api/books/library/{id}", userBookId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(get("/api/records/{id}", recordId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(get("/api/records").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(jsonPath("$.items", hasSize(0)));
    mockMvc.perform(get(URI.create(imageUrl))).andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("피드는 최신순이고, 페이지 단위로 나눠서 내려준다")
  void feedIsNewestFirstAndPaged() throws Exception {
    String token = signup().accessToken();
    long userBookId = addBook(token, "9788972218081", "밑줄 긋는 독서");
    long first = createRecord(token, userBookId, null, 1, "첫 번째 문장").get("id").asLong();
    long second = createRecord(token, userBookId, null, 2, "두 번째 문장").get("id").asLong();
    long third = createRecord(token, userBookId, null, 3, "세 번째 문장").get("id").asLong();

    mockMvc
        .perform(
            get("/api/records")
                .param("userBookId", String.valueOf(userBookId))
                .param("size", "2")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(jsonPath("$.items", hasSize(2)))
        .andExpect(jsonPath("$.items[0].id").value(third))
        .andExpect(jsonPath("$.items[1].id").value(second))
        .andExpect(jsonPath("$.items[0].imageUrl").isEmpty())
        .andExpect(jsonPath("$.hasNext").value(true));

    mockMvc
        .perform(
            get("/api/records")
                .param("userBookId", String.valueOf(userBookId))
                .param("size", "2")
                .param("page", "1")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.items[0].id").value(first))
        .andExpect(jsonPath("$.hasNext").value(false));
  }

  // ------------------------------------------------------------------ 권한 · 입력 검증

  @Test
  @DisplayName("다른 사용자의 책 · 기록 · 사진에는 접근할 수 없다")
  void otherUsersCannotAccessMyData() throws Exception {
    String owner = signup().accessToken();
    long ownerBookId = addBook(owner, "9788972218081", "밑줄 긋는 독서");
    String ownerImageKey = scan(owner, jpeg(200, 300)).get("imageKey").asText();
    long ownerRecordId = createRecord(owner, ownerBookId, ownerImageKey, 10, "내 문장").get("id").asLong();

    String intruder = signup().accessToken();
    long intruderBookId = addBook(intruder, "9788972218081", "밑줄 긋는 독서");

    // 조회 · 수정 · 삭제 모두 "없는 것"처럼 404
    mockMvc
        .perform(get("/api/records/{id}", ownerRecordId).header(HttpHeaders.AUTHORIZATION, bearer(intruder)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            put("/api/records/{id}", ownerRecordId)
                .header(HttpHeaders.AUTHORIZATION, bearer(intruder))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.createObjectNode().put("extractedText", "남의 문장 고치기").toString()))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(delete("/api/records/{id}", ownerRecordId).header(HttpHeaders.AUTHORIZATION, bearer(intruder)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            get("/api/records")
                .param("userBookId", String.valueOf(ownerBookId))
                .header(HttpHeaders.AUTHORIZATION, bearer(intruder)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(get("/api/books/library/{id}", ownerBookId).header(HttpHeaders.AUTHORIZATION, bearer(intruder)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(delete("/api/books/library/{id}", ownerBookId).header(HttpHeaders.AUTHORIZATION, bearer(intruder)))
        .andExpect(status().isNotFound());

    // 남의 서재 도서에 기록을 남기거나, 남의 사진을 내 기록에 붙일 수 없다
    mockMvc
        .perform(
            post("/api/records")
                .header(HttpHeaders.AUTHORIZATION, bearer(intruder))
                .contentType(MediaType.APPLICATION_JSON)
                .content(recordBody(ownerBookId, null, 1, "남의 책에 쓰기").toString()))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            post("/api/records")
                .header(HttpHeaders.AUTHORIZATION, bearer(intruder))
                .contentType(MediaType.APPLICATION_JSON)
                .content(recordBody(intruderBookId, ownerImageKey, 1, "남의 사진 붙이기").toString()))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            delete("/api/scans").param("imageKey", ownerImageKey).header(HttpHeaders.AUTHORIZATION, bearer(intruder)))
        .andExpect(status().isNotFound());

    // 침입자의 화면에는 아무 기록도 보이지 않고, 원래 주인의 기록은 그대로다
    mockMvc
        .perform(get("/api/records").header(HttpHeaders.AUTHORIZATION, bearer(intruder)))
        .andExpect(jsonPath("$.items", hasSize(0)));
    mockMvc
        .perform(get("/api/records/search").param("q", "문장").header(HttpHeaders.AUTHORIZATION, bearer(intruder)))
        .andExpect(jsonPath("$.items", hasSize(0)));
    mockMvc
        .perform(get("/api/records/{id}", ownerRecordId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.extractedText").value("내 문장"));
  }

  @Test
  @DisplayName("잘못된 업로드와 입력 값은 4xx로 거부한다")
  void validatesInput() throws Exception {
    String token = signup().accessToken();
    long userBookId = addBook(token, "9788972218081", "밑줄 긋는 독서");

    // 이미지가 아닌 파일
    mockMvc
        .perform(
            multipart("/api/scans")
                .file(new MockMultipartFile("image", "note.txt", "image/jpeg", "그냥 글자".getBytes(StandardCharsets.UTF_8)))
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.message").isNotEmpty());

    // 빈 파일, 파일 누락
    mockMvc
        .perform(
            multipart("/api/scans")
                .file(new MockMultipartFile("image", "empty.jpg", "image/jpeg", new byte[0]))
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(multipart("/api/scans").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isBadRequest());

    // 문장이 비어 있는 기록, 범위를 벗어난 페이지 번호
    mockMvc
        .perform(
            post("/api/records")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(recordBody(userBookId, null, 1, "   ").toString()))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            post("/api/records")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(recordBody(userBookId, null, 0, "문장").toString()))
        .andExpect(status().isBadRequest());

    // 형식이 틀린 파라미터, 없는 주소
    mockMvc
        .perform(get("/api/records/not-a-number").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get("/api/records/daily").param("date", "2026-13-40").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get("/api/records/calendar").param("year", "2026").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get("/api/no-such-endpoint").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").isNotEmpty());
  }

  // ------------------------------------------------------------------ 도우미

  private record Account(String email, String accessToken, String refreshToken) {}

  private Account signup() throws Exception {
    String email = "reader-" + UUID.randomUUID() + "@example.com";
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/signup")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(credentials(email).put("nickname", "독서가").toString()))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode tokens = json(result);
    return new Account(email, tokens.get("accessToken").asText(), tokens.get("refreshToken").asText());
  }

  private ObjectNode credentials(String email) {
    return objectMapper.createObjectNode().put("email", email).put("password", "password-1234");
  }

  private ObjectNode book(String isbn, String title) {
    return objectMapper
        .createObjectNode()
        .put("isbn", isbn)
        .put("title", title)
        .put("author", "홍길동, 김철수")
        .put("thumbnailUrl", "https://example.com/cover.jpg")
        .put("publisher", "책방");
  }

  private long addBook(String token, String isbn, String title) throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                post("/api/books/library")
                    .header(HttpHeaders.AUTHORIZATION, bearer(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(book(isbn, title).toString()))
            .andExpect(status().isOk())
            .andReturn();
    return json(result).get("userBookId").asLong();
  }

  private JsonNode scan(String token, byte[] image) throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                multipart("/api/scans")
                    .file(new MockMultipartFile("image", "page.jpg", "image/jpeg", image))
                    .header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isCreated())
            .andReturn();
    return json(result);
  }

  private ObjectNode recordBody(long userBookId, String imageKey, Integer pageNumber, String text) {
    ObjectNode body = objectMapper.createObjectNode();
    body.put("userBookId", userBookId);
    body.put("imageKey", imageKey);
    body.put("pageNumber", pageNumber);
    body.put("extractedText", text);
    return body;
  }

  private JsonNode createRecord(String token, long userBookId, String imageKey, Integer pageNumber, String text)
      throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                post("/api/records")
                    .header(HttpHeaders.AUTHORIZATION, bearer(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(recordBody(userBookId, imageKey, pageNumber, text).toString()))
            .andExpect(status().isCreated())
            .andReturn();
    return json(result);
  }

  private JsonNode json(MvcResult result) throws Exception {
    return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
  }

  private static String bearer(String token) {
    return "Bearer " + token;
  }

  private static byte[] jpeg(int width, int height) throws Exception {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ImageIO.write(image, "jpg", out);
    return out.toByteArray();
  }
}
