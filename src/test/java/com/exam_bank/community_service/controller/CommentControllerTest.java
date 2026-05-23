package com.exam_bank.community_service.controller;

import com.exam_bank.community_service.dto.CommentPinRequest;
import com.exam_bank.community_service.dto.CommentRequest;
import com.exam_bank.community_service.dto.CommentResponse;
import com.exam_bank.community_service.dto.CommentVoteRequest;
import com.exam_bank.community_service.entity.Comment;
import com.exam_bank.community_service.entity.VoteType;
import com.exam_bank.community_service.repository.CommentRepository;
import com.exam_bank.community_service.repository.CommentVoteRepository;
import com.exam_bank.community_service.security.SecurityUtils;
import com.exam_bank.community_service.service.CommentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DisplayName("CommentController Integration Tests")
class CommentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private CommentService commentService;

    @MockitoBean
    private CommentRepository commentRepository;

    @MockitoBean
    private CommentVoteRepository commentVoteRepository;

    @MockitoBean
    private SecurityUtils securityUtils;

    // -------------------------------------------------------------------------
    // Helper factories
    // -------------------------------------------------------------------------

    private CommentResponse makeResponse(Long id, String content, int upvotes, int downvotes,
            boolean pinned, VoteType userVote) {
        CommentResponse r = new CommentResponse();
        r.setId(id);
        r.setContent(content);
        r.setUpvotes(upvotes);
        r.setDownvotes(downvotes);
        r.setPinned(pinned);
        r.setUserVote(userVote);
        r.setReplyCount(0);
        return r;
    }

    // ========================================================================
    // POST /comments — create
    // ========================================================================

    @Nested
    @DisplayName("POST /comments")
    class CreateCommentTests {

        @Test
        @DisplayName("201 Created — creates comment and returns CommentResponse")
        void createsCommentReturns201() throws Exception {
            Comment savedEntity = new Comment();
            savedEntity.setId(1L);
            savedEntity.setContent("Great exam!");
            savedEntity.setUserId(10L);
            CommentResponse response = makeResponse(1L, "Great exam!", 0, 0, false, VoteType.NONE);
            response.setAuthorName("Teacher One");
            response.setAuthorAvatarUrl("/api/v1/auth/users/10/avatar");
            when(commentService.create(any(CommentRequest.class))).thenReturn(savedEntity);
            when(commentService.toResponse(savedEntity)).thenReturn(response);

            CommentRequest request = new CommentRequest();
            request.setUserId(10L);
            request.setTargetId(100L);
            request.setContent("Great exam!");

            mockMvc.perform(post("/comments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").value(1))
                    .andExpect(jsonPath("$.content").value("Great exam!"))
                    .andExpect(jsonPath("$.authorName").value("Teacher One"))
                    .andExpect(jsonPath("$.authorAvatarUrl").value("/api/v1/auth/users/10/avatar"));
        }

        @Test
        @DisplayName("400 Bad Request — content is blank")
        void returns400WhenContentIsBlank() throws Exception {
            CommentRequest request = new CommentRequest();
            request.setUserId(10L);
            request.setTargetId(100L);
            request.setContent("");

            mockMvc.perform(post("/comments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("400 Bad Request — userId is null")
        void returns400WhenUserIdIsNull() throws Exception {
            CommentRequest request = new CommentRequest();
            request.setUserId(null);
            request.setTargetId(100L);
            request.setContent("Some content");

            mockMvc.perform(post("/comments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }
    }

    // ========================================================================
    // GET /comments/exam/{id}
    // ========================================================================

    @Nested
    @DisplayName("GET /comments/exam/{id}")
    class GetCommentsByExamTests {

        @Test
        @DisplayName("200 OK — returns list of CommentResponse")
        void returns200WithCommentList() throws Exception {
            CommentResponse root = makeResponse(1L, "Root comment", 5, 1, true, VoteType.UP);
            root.setAuthorName("Teacher One");
            root.setAuthorAvatarUrl("/api/v1/auth/users/10/avatar");
            CommentResponse reply = makeResponse(2L, "Reply comment", 2, 0, false, VoteType.NONE);
            reply.setAuthorName("Student Two");
            root.setReplies(List.of(reply));

            when(commentService.getByExam(100L)).thenReturn(List.of(root));

            mockMvc.perform(get("/comments/exam/100"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").value(1))
                    .andExpect(jsonPath("$[0].content").value("Root comment"))
                    .andExpect(jsonPath("$[0].upvotes").value(5))
                    .andExpect(jsonPath("$[0].downvotes").value(1))
                    .andExpect(jsonPath("$[0].pinned").value(true))
                    .andExpect(jsonPath("$[0].userVote").value("UP"))
                    .andExpect(jsonPath("$[0].authorName").value("Teacher One"))
                    .andExpect(jsonPath("$[0].authorAvatarUrl").value("/api/v1/auth/users/10/avatar"))
                    .andExpect(jsonPath("$[0].replies[0].id").value(2))
                    .andExpect(jsonPath("$[0].replies[0].content").value("Reply comment"))
                    .andExpect(jsonPath("$[0].replies[0].authorName").value("Student Two"));
        }

        @Test
        @DisplayName("200 OK — returns empty list when no comments exist")
        void returns200WithEmptyListWhenNoComments() throws Exception {
            when(commentService.getByExam(999L)).thenReturn(List.of());

            mockMvc.perform(get("/comments/exam/999"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray())
                    .andExpect(jsonPath("$").isEmpty());
        }
    }

    // ========================================================================
    // POST /comments/{id}/vote
    // ========================================================================

    @Nested
    @DisplayName("POST /comments/{id}/vote")
    class VoteTests {

        @Test
        @DisplayName("200 OK — votes and returns updated CommentResponse")
        void votesSuccessfullyReturns200() throws Exception {
            CommentResponse mockResponse = makeResponse(5L, "Vote me", 10, 3, false, VoteType.UP);

            CommentVoteRequest request = new CommentVoteRequest();
            request.setVoteType(VoteType.UP);

            when(commentService.vote(eq(5L), any(CommentVoteRequest.class))).thenReturn(mockResponse);

            mockMvc.perform(post("/comments/5/vote")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(5))
                    .andExpect(jsonPath("$.upvotes").value(10))
                    .andExpect(jsonPath("$.downvotes").value(3))
                    .andExpect(jsonPath("$.userVote").value("UP"));
        }

        @Test
        @DisplayName("400 Bad Request — invalid VoteType (null)")
        void returns400WhenVoteTypeIsInvalid() throws Exception {
            CommentVoteRequest request = new CommentVoteRequest();
            request.setVoteType(null);

            mockMvc.perform(post("/comments/5/vote")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }
    }

    // ========================================================================
    // POST /comments/{id}/pin
    // ========================================================================

    @Nested
    @DisplayName("POST /comments/{id}/pin")
    @WithMockUser(roles = "ADMIN")
    class PinTests {

        @Test
        @DisplayName("200 OK — pins comment and returns updated CommentResponse")
        void pinsCommentReturns200() throws Exception {
            CommentResponse pinned = makeResponse(3L, "Important comment", 0, 0, true, VoteType.NONE);

            CommentPinRequest request = new CommentPinRequest();
            request.setPinned(true);

            when(commentService.pin(eq(3L), any(CommentPinRequest.class))).thenReturn(pinned);

            mockMvc.perform(post("/comments/3/pin")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(3))
                    .andExpect(jsonPath("$.pinned").value(true));
        }

        @Test
        @DisplayName("200 OK — unpin comment (pinned=false)")
        void unpinsCommentReturns200() throws Exception {
            CommentResponse unpinned = makeResponse(4L, "Normal comment", 0, 0, false, VoteType.NONE);

            CommentPinRequest request = new CommentPinRequest();
            request.setPinned(false);

            when(commentService.pin(eq(4L), any(CommentPinRequest.class))).thenReturn(unpinned);

            mockMvc.perform(post("/comments/4/pin")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(4))
                    .andExpect(jsonPath("$.pinned").value(false));
        }
    }
}
