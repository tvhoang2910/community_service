package com.exam_bank.community_service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.exam_bank.community_service.config.WebSecurityConfig;
import com.exam_bank.community_service.controller.CommentController;
import com.exam_bank.community_service.dto.CommentRequest;
import com.exam_bank.community_service.dto.CommentResponse;
import com.exam_bank.community_service.dto.CommentVoteRequest;
import com.exam_bank.community_service.entity.Comment;
import com.exam_bank.community_service.entity.VoteType;
import com.exam_bank.community_service.service.CommentService;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Integration tests for CommentController.
 *
 * Uses @WebMvcTest slice with real security filter chain via
 * @Import(WebSecurityConfig). Security is tested using Spring Security's JWT
 * RequestPostProcessor ({@code jwt()}) instead of raw Bearer tokens, avoiding
 * any dependency on a real JWT signing key at test time.
 */
@WebMvcTest(CommentController.class)
@Import(WebSecurityConfig.class)
@TestPropertySource(properties = {
        "auth.jwt.issuer=auth_service",
        "auth.jwt.secret=VjNyeVNlY3VyZVNlY3JldEtleUZvckF1dGhTZXJ2aWNlMTIzNDU2Nzg5MDE=",
        "app.cors.allowed-origins=http://localhost:5173",
        "auth.service.base-url=http://localhost:8080",
        "auth.service.internal-token=test-token"
})
class CommentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private CommentService commentService;

    // Replaces the real JwtDecoder so the filter chain starts up cleanly
    @MockitoBean
    private JwtDecoder jwtDecoder;

    // -------------------------------------------------------------------------
    // GET /comments/exam/{id}
    // -------------------------------------------------------------------------

    @Test
    void getComments_whenExamHasComments_returns200WithList() throws Exception {
        CommentResponse root = makeResponse(1L, "Root comment", 5, 1, false);
        CommentResponse reply = makeResponse(2L, "Reply here", 0, 0, false);
        root.setReplies(List.of(reply));

        when(commentService.getByExam(100L)).thenReturn(List.of(root));

        mockMvc.perform(get("/comments/exam/100")
                .with(jwt().jwt(b -> b
                        .issuer("auth_service")
                        .subject("user-42")
                        .claim("role", "USER")
                        .claim("userId", 42L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].content").value("Root comment"))
                .andExpect(jsonPath("$[0].upvotes").value(5))
                .andExpect(jsonPath("$[0].replies[0].id").value(2));
    }

    @Test
    void getComments_whenExamHasNoComments_returns200WithEmptyList() throws Exception {
        when(commentService.getByExam(999L)).thenReturn(List.of());

        mockMvc.perform(get("/comments/exam/999")
                .with(jwt().jwt(b -> b
                        .issuer("auth_service")
                        .subject("user-42")
                        .claim("role", "USER")
                        .claim("userId", 42L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void getComments_whenUnauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/comments/exam/100"))
                .andExpect(status().isUnauthorized());

        verify(commentService, never()).getByExam(any());
    }

    // -------------------------------------------------------------------------
    // POST /comments — create
    // -------------------------------------------------------------------------

    @Test
    void createComment_whenAuthenticated_returns201() throws Exception {
        Comment saved = new Comment();
        saved.setId(10L);
        saved.setUserId(42L);
        saved.setContent("Great exam!");
        saved.setTargetId(100L);
        saved.setCreatedAt(Instant.now());
        CommentResponse response = new CommentResponse(saved);
        response.setAuthorName("Nguyen Van A");

        when(commentService.create(any(CommentRequest.class))).thenReturn(saved);
        when(commentService.toResponse(saved)).thenReturn(response);

        CommentRequest req = buildCommentRequest(42L, 100L, null, "Great exam!");

        mockMvc.perform(post("/comments")
                .with(jwt().jwt(b -> b
                        .issuer("auth_service")
                        .subject("user-42")
                        .claim("role", "USER")
                        .claim("userId", 42L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.content").value("Great exam!"))
                .andExpect(jsonPath("$.authorName").value("Nguyen Van A"));
    }

    @Test
    void createComment_whenUnauthenticated_returns401() throws Exception {
        CommentRequest req = buildCommentRequest(42L, 100L, null, "Should fail");

        mockMvc.perform(post("/comments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());

        verify(commentService, never()).create(any());
    }

    @Test
    void createComment_whenContentEmpty_returns400() throws Exception {
        CommentRequest req = buildCommentRequest(42L, 100L, null, "");

        mockMvc.perform(post("/comments")
                .with(jwt().jwt(b -> b
                        .issuer("auth_service")
                        .subject("user-42")
                        .claim("role", "USER")
                        .claim("userId", 42L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());

        verify(commentService, never()).create(any());
    }

    @Test
    void createComment_whenUserIdNull_returns400() throws Exception {
        CommentRequest req = buildCommentRequest(null, 100L, null, "Hello");

        mockMvc.perform(post("/comments")
                .with(jwt().jwt(b -> b
                        .issuer("auth_service")
                        .subject("user-42")
                        .claim("role", "USER")
                        .claim("userId", 42L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());

        verify(commentService, never()).create(any());
    }

    @Test
    void createComment_whenTargetIdNull_returns400() throws Exception {
        CommentRequest req = buildCommentRequest(42L, null, null, "Hello");

        mockMvc.perform(post("/comments")
                .with(jwt().jwt(b -> b
                        .issuer("auth_service")
                        .subject("user-42")
                        .claim("role", "USER")
                        .claim("userId", 42L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());

        verify(commentService, never()).create(any());
    }

    @Test
    void createReply_whenParentIdProvided_returns201WithParentId() throws Exception {
        Comment saved = new Comment();
        saved.setId(20L);
        saved.setUserId(42L);
        saved.setContent("This is a reply");
        saved.setTargetId(100L);
        saved.setParentId(10L);
        saved.setCreatedAt(Instant.now());
        CommentResponse response = new CommentResponse(saved);
        response.setAuthorName("Nguyen Van A");

        when(commentService.create(any(CommentRequest.class))).thenReturn(saved);
        when(commentService.toResponse(saved)).thenReturn(response);

        CommentRequest req = buildCommentRequest(42L, 100L, 10L, "This is a reply");

        mockMvc.perform(post("/comments")
                .with(jwt().jwt(b -> b
                        .issuer("auth_service")
                        .subject("user-42")
                        .claim("role", "USER")
                        .claim("userId", 42L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(20))
                .andExpect(jsonPath("$.parentId").value(10));
    }

    // -------------------------------------------------------------------------
    // POST /comments/{id}/vote
    // -------------------------------------------------------------------------

    @Test
    void vote_whenAuthenticated_returns200WithUpdatedCounts() throws Exception {
        CommentResponse voted = makeResponse(5L, "Voted comment", 11, 2, false);
        voted.setUserVote(VoteType.UP);

        when(commentService.vote(eq(5L), any(CommentVoteRequest.class))).thenReturn(voted);

        CommentVoteRequest req = new CommentVoteRequest();
        req.setVoteType(VoteType.UP);

        mockMvc.perform(post("/comments/5/vote")
                .with(jwt().jwt(b -> b
                        .issuer("auth_service")
                        .subject("user-42")
                        .claim("role", "USER")
                        .claim("userId", 42L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.upvotes").value(11))
                .andExpect(jsonPath("$.userVote").value("UP"));
    }

    @Test
    void vote_whenVoteTypeNull_returns400() throws Exception {
        CommentVoteRequest req = new CommentVoteRequest();
        req.setVoteType(null);

        mockMvc.perform(post("/comments/5/vote")
                .with(jwt().jwt(b -> b
                        .issuer("auth_service")
                        .subject("user-42")
                        .claim("role", "USER")
                        .claim("userId", 42L)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());

        verify(commentService, never()).vote(any(), any());
    }

    // -------------------------------------------------------------------------
    // POST /comments/{id}/pin — requires ADMIN/CONTRIBUTOR/TEACHER role
    // -------------------------------------------------------------------------

    @Test
    void pin_whenAdmin_returns200WithPinnedTrue() throws Exception {
        CommentResponse pinned = makeResponse(3L, "Important!", 0, 0, true);

        when(commentService.pin(eq(3L), any())).thenReturn(pinned);

        mockMvc.perform(post("/comments/3/pin")
                .with(jwt().jwt(b -> b
                        .issuer("auth_service")
                        .subject("user-1")
                        .claim("role", "ADMIN")
                        .claim("userId", 1L))
                        .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                "ROLE_ADMIN")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pinned\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pinned").value(true));
    }

    @Test
    void pin_whenRegularUser_returns400AccessDenied() throws Exception {
        // The GlobalExceptionHandler maps AccessDeniedException (a RuntimeException) to
        // 400.
        // The response body contains "Access Denied" confirming the authorization
        // failure.
        mockMvc.perform(post("/comments/3/pin")
                .with(jwt().jwt(b -> b
                        .issuer("auth_service")
                        .subject("user-42")
                        .claim("role", "USER")
                        .claim("userId", 42L))
                        .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                "ROLE_USER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pinned\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Access Denied"));

        verify(commentService, never()).pin(any(), any());
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private CommentRequest buildCommentRequest(Long userId, Long targetId, Long parentId, String content) {
        CommentRequest req = new CommentRequest();
        req.setUserId(userId);
        req.setTargetId(targetId);
        req.setParentId(parentId);
        req.setContent(content);
        return req;
    }

    private CommentResponse makeResponse(Long id, String content, int upvotes, int downvotes, boolean pinned) {
        CommentResponse r = new CommentResponse();
        r.setId(id);
        r.setContent(content);
        r.setUpvotes(upvotes);
        r.setDownvotes(downvotes);
        r.setPinned(pinned);
        r.setUserVote(VoteType.NONE);
        r.setReplyCount(0);
        return r;
    }
}
