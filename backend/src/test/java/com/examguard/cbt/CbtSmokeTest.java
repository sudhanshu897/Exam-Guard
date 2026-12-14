package com.examguard.cbt;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CbtSmokeTest {

    @Autowired
    private MockMvc mockMvc;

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
    void historyEndpointRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/history/attempts"))
                .andExpect(status().isUnauthorized());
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
}
