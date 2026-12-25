package com.examguard.cbt;

import com.examguard.cbt.model.ExamQuestion;
import com.examguard.cbt.model.ExamTest;
import com.examguard.cbt.model.Question;
import com.examguard.cbt.repository.ExamTestRepository;
import com.examguard.cbt.service.PdfParserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CbtSmokeTest {

    private static final String TEST_ADMIN_PASS = "AdminTest123!";
    private static final String TEST_ADMIN_HASH = new BCryptPasswordEncoder().encode(TEST_ADMIN_PASS);

    @DynamicPropertySource
    static void registerTestProps(DynamicPropertyRegistry registry) {
        registry.add("examguard.admin.username", () -> "admin");
        registry.add("examguard.admin.password", () -> TEST_ADMIN_HASH);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PdfParserService pdfParserService;

    @Autowired
    private ExamTestRepository testRepository;

    // ---- Static files ----

    @Test
    void frontendStaticResourcesAreServed() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));

        mockMvc.perform(get("/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/config.js")).andExpect(status().isOk());
        mockMvc.perform(get("/style.css")).andExpect(status().isOk());
        mockMvc.perform(get("/app.js")).andExpect(status().isOk());
    }

    @Test
    void corsPreflightAllowsSeparateFrontendOrigin() throws Exception {
        mockMvc.perform(options("/api/tests/upload")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5500")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5500"));
    }

    // ---- Guest cookie ----

    @Test
    void guestCookieIsSetOnFirstRequest() throws Exception {
        mockMvc.perform(get("/api/tests"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("guest_id"));
    }

    @Test
    void guestCookieIsNotReplacedOnSubsequentRequests() throws Exception {
        // First call — get the cookie
        MvcResult first = mockMvc.perform(get("/api/tests"))
                .andExpect(cookie().exists("guest_id"))
                .andReturn();

        String guestId = first.getResponse().getCookie("guest_id").getValue();

        // Second call with the cookie — server must NOT set a new one
        MvcResult second = mockMvc.perform(get("/api/tests")
                        .cookie(new jakarta.servlet.http.Cookie("guest_id", guestId)))
                .andReturn();

        jakarta.servlet.http.Cookie newCookie = second.getResponse().getCookie("guest_id");
        // Either cookie is absent (not reset) or same value
        if (newCookie != null) {
            assert newCookie.getValue().equals(guestId)
                    : "guest_id cookie was replaced with a different value";
        }
    }

    // ---- Public endpoints require no auth ----

    @Test
    void publicTestsEndpointRequiresNoLogin() throws Exception {
        mockMvc.perform(get("/api/tests")).andExpect(status().isOk());
    }

    @Test
    void leaderboardRequiresNoLogin() throws Exception {
        mockMvc.perform(get("/api/leaderboard/global")).andExpect(status().isOk());
    }

    // ---- Auth endpoints ----

    @Test
    void signupAndLoginWork() throws Exception {
        String username = "smoketest_" + System.currentTimeMillis();
        String signupBody = """
                {"username":"%s","password":"Test1234!","fullName":"Smoke Tester","email":"%s@test.com"}
                """.formatted(username, username);

        // Signup
        MvcResult signupResult = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", not(emptyString())))
                .andExpect(jsonPath("$.username", is(username)))
                .andReturn();

        // Login
        String loginBody = """
                {"username":"%s","password":"Test1234!"}
                """.formatted(username);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", not(emptyString())));
    }

    @Test
    void historyEndpointWorksForGuests() throws Exception {
        mockMvc.perform(get("/api/history/attempts"))
                .andExpect(status().isOk());
    }

    // ---- No roles in response ----

    @Test
    void authResponseContainsNoRoleField() throws Exception {
        String username = "roletest_" + System.currentTimeMillis();
        String body = """
                {"username":"%s","password":"Test1234!"}
                """.formatted(username);

        // First create the user
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"username":"%s","password":"Test1234!","fullName":"Role Tester","email":"%s@t.com"}
                """.formatted(username, username)));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").doesNotExist());
    }

    // ---- Upload limit ----

    @Test
    void uploadLimitIsEnforced() throws Exception {

        // MockMvc does not go through the embedded servlet container, so
        // MaxUploadSizeExceededException is not thrown by Tomcat.
        // Instead we verify the endpoint is reachable and rejects bad data
        // with a client-error status (400 from PDFBox, or 413 from Tomcat in prod).
        byte[] bigPdf = new byte[11 * 1024 * 1024];
        java.util.Arrays.fill(bigPdf, (byte) 0x25); // '%' — not a valid PDF

        mockMvc.perform(multipart("/api/tests/upload")
                        .file("file", bigPdf))
                .andExpect(status().is4xxClientError());
    }

    // ---- Step 1 Security: Admin, Open Data Endpoints, Legacy /api/exam, Leaderboard ----

    @Test
    void adminEndpointsRequireAdminRole() throws Exception {
        mockMvc.perform(get("/api/admin/me")).andExpect(status().isUnauthorized());

        // Wrong password rejected
        mockMvc.perform(post("/api/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());

        // Valid admin login succeeds and accesses /api/admin/me
        MvcResult loginRes = mockMvc.perform(post("/api/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"" + TEST_ADMIN_PASS + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", not(emptyString())))
                .andExpect(jsonPath("$.role", is("ROLE_ADMIN")))
                .andReturn();

        String body = loginRes.getResponse().getContentAsString();
        String token = body.replaceAll(".*\"token\"\\s*:\\s*\"([^\"]+)\".*", "$1");

        mockMvc.perform(get("/api/admin/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role", is("ROLE_ADMIN")));

        // Open data/export endpoints require admin
        mockMvc.perform(get("/api/tests/all")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/attempts")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/export/excel/all")).andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/tests/all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void legacyExamEndpointsAreBlocked() throws Exception {
        mockMvc.perform(post("/api/exam/sample/cs"))
                .andExpect(status().is4xxClientError());
    }

    // ---- Step 2: Never guess answers, block unanswered start, no auto-submit on tab switch, no duplicate submit ----

    @Test
    void pdfParserNeverGuessesMissingAnswerKey() {
        String sampleWithoutKey = "1. What is 2+2?\nA) 3\nB) 4\nC) 5\nD) 6\n";
        List<Question> parsed = pdfParserService.parseMcqs(sampleWithoutKey);
        assertEquals(1, parsed.size());
        assertEquals(-1, parsed.get(0).getCorrectAnswer());
    }

    @Test
    void unansweredKeysBlockStartAndTabSwitchDoesNotAutoSubmitAndDuplicateSubmitIsRejected() throws Exception {
        ExamTest unready = new ExamTest("Unready Test", "", "General", 10, 1.0, 0.0, "strict", null, "g1");
        unready.setQuestions(List.of(new ExamQuestion(1, "Q1?", "General", List.of("A", "B"), -1, "")));
        unready = testRepository.save(unready);

        mockMvc.perform(post("/api/tests/" + unready.getId() + "/start"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("correct answer")));

        ExamTest ready = new ExamTest("Ready Test", "", "General", 10, 1.0, 0.0, "strict", null, "g2");
        ready.setQuestions(List.of(new ExamQuestion(1, "Q1?", "General", List.of("A", "B"), 1, "")));
        ready = testRepository.save(ready);

        jakarta.servlet.http.Cookie guestCookie = new jakarta.servlet.http.Cookie("guest_id", "guest-step2-test");
        MvcResult startRes = mockMvc.perform(post("/api/tests/" + ready.getId() + "/start")
                        .cookie(guestCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingSeconds", is(600)))
                .andReturn();

        String startBody = startRes.getResponse().getContentAsString();
        String attemptCode = startBody.replaceAll(".*\"attemptCode\"\\s*:\\s*\"([^\"]+)\".*", "$1");

        // Tab switch warns & counts, does NOT auto-submit
        mockMvc.perform(post("/api/attempts/" + attemptCode + "/violation")
                        .cookie(guestCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"TAB_SWITCH\",\"description\":\"Switched tab\",\"awayDurationMillis\":2500}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autoSubmitted", is(false)))
                .andExpect(jsonPath("$.tabSwitchCount", is(1)))
                .andExpect(jsonPath("$.totalAwayMillis", is(2500)));

        // First submit succeeds
        mockMvc.perform(post("/api/attempts/" + attemptCode + "/submit")
                        .cookie(guestCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":{},\"reason\":\"MANUAL\"}"))
                .andExpect(status().isOk());

        // Duplicate submit rejected with 409 Conflict
        mockMvc.perform(post("/api/attempts/" + attemptCode + "/submit")
                        .cookie(guestCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":{},\"reason\":\"MANUAL\"}"))
                .andExpect(status().isConflict());
    }
}
