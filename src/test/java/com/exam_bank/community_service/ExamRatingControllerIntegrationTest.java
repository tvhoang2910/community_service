package com.exam_bank.community_service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.exam_bank.community_service.config.WebSecurityConfig;
import com.exam_bank.community_service.controller.ExamRatingController;
import com.exam_bank.community_service.dto.ExamRatingRequest;
import com.exam_bank.community_service.dto.ExamRatingSummaryResponse;
import com.exam_bank.community_service.service.ExamRatingService;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Integration tests for ExamRatingController.
 *
 * Uses @WebMvcTest slice + real security filter chain to verify HTTP semantics,
 * auth enforcement, and validation of the rating endpoints.
 */
@WebMvcTest(ExamRatingController.class)
@Import(WebSecurityConfig.class)
@TestPropertySource(properties = {
        "auth.jwt.issuer=auth_service",
        "auth.jwt.secret=VjNyeVNlY3VyZVNlY3JldEtleUZvckF1dGhTZXJ2aWNlMTIzNDU2Nzg5MDE=",
        "app.cors.allowed-origins=http://localhost:5173",
        "auth.service.base-url=http://localhost:8080",
        "auth.service.internal-token=test-token"
})
class ExamRatingControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private ExamRatingService examRatingService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void setupJwt() {
        when(jwtDecoder.decode("valid-token")).thenReturn(buildJwt(42L, "USER"));
        when(jwtDecoder.decode("bad-token")).thenThrow(new JwtException("Invalid"));
    }

    // -------------------------------------------------------------------------
    // POST /ratings — rate an exam
    // -------------------------------------------------------------------------

    @Test
    void submitRating_whenAuthenticatedWithValidScore_returns200WithSummary() throws Exception {
        ExamRatingSummaryResponse summary = new ExamRatingSummaryResponse(200L, 4.5, 10L, 5);

        when(examRatingService.rateExam(any(ExamRatingRequest.class))).thenReturn(summary);

        ExamRatingRequest req = new ExamRatingRequest();
        req.setExamId(200L);
        req.setRating(5);

        mockMvc.perform(post("/ratings")
                .header("Authorization", "Bearer valid-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.examId").value(200))
                .andExpect(jsonPath("$.averageRating").value(4.5))
                .andExpect(jsonPath("$.ratingCount").value(10))
                .andExpect(jsonPath("$.userRating").value(5));
    }

    @Test
    void submitRating_whenUnauthenticated_returns401() throws Exception {
        ExamRatingRequest req = new ExamRatingRequest();
        req.setExamId(200L);
        req.setRating(4);

        mockMvc.perform(post("/ratings")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());

        verify(examRatingService, never()).rateExam(any());
    }

    @Test
    void submitRating_whenScoreBelow1_returns400() throws Exception {
        ExamRatingRequest req = new ExamRatingRequest();
        req.setExamId(200L);
        req.setRating(0);

        mockMvc.perform(post("/ratings")
                .header("Authorization", "Bearer valid-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());

        verify(examRatingService, never()).rateExam(any());
    }

    @Test
    void submitRating_whenScoreAbove5_returns400() throws Exception {
        ExamRatingRequest req = new ExamRatingRequest();
        req.setExamId(200L);
        req.setRating(6);

        mockMvc.perform(post("/ratings")
                .header("Authorization", "Bearer valid-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());

        verify(examRatingService, never()).rateExam(any());
    }

    @Test
    void submitRating_whenExamIdNull_returns400() throws Exception {
        ExamRatingRequest req = new ExamRatingRequest();
        req.setExamId(null);
        req.setRating(3);

        mockMvc.perform(post("/ratings")
                .header("Authorization", "Bearer valid-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());

        verify(examRatingService, never()).rateExam(any());
    }

    // -------------------------------------------------------------------------
    // GET /ratings/exams/{examId} — get rating summary for a single exam
    // -------------------------------------------------------------------------

    @Test
    void getRating_forExam_returns200WithSummary() throws Exception {
        ExamRatingSummaryResponse summary = new ExamRatingSummaryResponse(300L, 3.8, 5L, null);

        when(examRatingService.getSummary(300L)).thenReturn(summary);

        mockMvc.perform(get("/ratings/exams/300")
                .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.examId").value(300))
                .andExpect(jsonPath("$.averageRating").value(3.8))
                .andExpect(jsonPath("$.ratingCount").value(5));
    }

    @Test
    void getRating_whenUnauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/ratings/exams/300"))
                .andExpect(status().isUnauthorized());

        verify(examRatingService, never()).getSummary(any());
    }

    // -------------------------------------------------------------------------
    // GET /ratings/exams?examIds=... — get summaries for multiple exams
    // -------------------------------------------------------------------------

    @Test
    void getSummaries_forMultipleExams_returns200WithList() throws Exception {
        List<ExamRatingSummaryResponse> summaries = List.of(
                new ExamRatingSummaryResponse(10L, 4.0, 3L, 4),
                new ExamRatingSummaryResponse(20L, 2.5, 2L, null));

        when(examRatingService.getSummaries(eq(List.of(10L, 20L)))).thenReturn(summaries);

        mockMvc.perform(get("/ratings/exams")
                .header("Authorization", "Bearer valid-token")
                .param("examIds", "10", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].examId").value(10))
                .andExpect(jsonPath("$[1].examId").value(20));
    }

    // -------------------------------------------------------------------------
    // Update rating — re-POST with new score (upsert semantics)
    // -------------------------------------------------------------------------

    @Test
    void updateRating_whenUserReRates_returns200WithUpdatedAverage() throws Exception {
        // First rating returns 5, then user updates to 3 — service handles upsert
        ExamRatingSummaryResponse updated = new ExamRatingSummaryResponse(200L, 3.0, 1L, 3);

        when(examRatingService.rateExam(any(ExamRatingRequest.class))).thenReturn(updated);

        ExamRatingRequest req = new ExamRatingRequest();
        req.setExamId(200L);
        req.setRating(3);

        mockMvc.perform(post("/ratings")
                .header("Authorization", "Bearer valid-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userRating").value(3))
                .andExpect(jsonPath("$.averageRating").value(3.0));
    }

    // -------------------------------------------------------------------------
    // Helper
    // -------------------------------------------------------------------------

    private Jwt buildJwt(Long userId, String role) {
        return new Jwt(
                "valid-token",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of("alg", "HS256"),
                Map.of(
                        "iss", "auth_service",
                        "sub", "user-" + userId,
                        "role", role,
                        "userId", userId));
    }
}
