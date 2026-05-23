package com.exam_bank.community_service.service;

import com.exam_bank.community_service.dto.CommentPinRequest;
import com.exam_bank.community_service.dto.CommentRequest;
import com.exam_bank.community_service.dto.CommentResponse;
import com.exam_bank.community_service.dto.CommentVoteRequest;
import com.exam_bank.community_service.entity.Comment;
import com.exam_bank.community_service.entity.CommentTargetType;
import com.exam_bank.community_service.entity.CommentVote;
import com.exam_bank.community_service.entity.VoteType;
import com.exam_bank.community_service.repository.CommentRepository;
import com.exam_bank.community_service.repository.CommentVoteRepository;
import com.exam_bank.community_service.security.SecurityUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CommentService Unit Tests")
class CommentServiceTest {

    @Mock
    private CommentRepository repo;

    @Mock
    private CommentVoteRepository voteRepo;

    @Mock
    private SecurityUtils securityUtils;

    @Mock
    private AuthUserLookupClient authUserLookupClient;

    @InjectMocks
    private CommentService service;

    // -------------------------------------------------------------------------
    // Helper factories
    // -------------------------------------------------------------------------

    private Comment makeComment(Long id, Long userId, Long targetId, Long parentId, String content, boolean pinned) {
        Comment c = new Comment();
        c.setId(id);
        c.setUserId(userId);
        c.setTargetType(CommentTargetType.ONLINE_EXAM);
        c.setTargetId(targetId);
        c.setContent(content);
        c.setPinned(pinned);
        c.setParentId(parentId);
        return c;
    }

    private CommentRequest makeRequest(Long userId, Long targetId, Long parentId, String content) {
        CommentRequest req = new CommentRequest();
        req.setUserId(userId);
        req.setTargetId(targetId);
        req.setParentId(parentId);
        req.setContent(content);
        return req;
    }

    private CommentVoteRequest voteReq(VoteType type) {
        CommentVoteRequest req = new CommentVoteRequest();
        req.setVoteType(type);
        return req;
    }

    private CommentVote vote(Long userId, Long commentId, VoteType type) {
        CommentVote vote = new CommentVote();
        vote.setUserId(userId);
        vote.setCommentId(commentId);
        vote.setVoteType(type);
        return vote;
    }

    // ========================================================================
    // NESTED: create
    // ========================================================================

    @Nested
    @DisplayName("create()")
    class CreateTests {

        @Test
        @DisplayName("happy path: creates comment successfully")
        void createsCommentSuccessfully() {
            CommentRequest req = makeRequest(1L, 100L, null, "Great exam!");

            when(repo.save(any(Comment.class))).thenAnswer(invocation -> {
                Comment saved = invocation.getArgument(0);
                saved.setId(10L);
                return saved;
            });

            Comment result = service.create(req);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(10L);
            assertThat(result.getUserId()).isEqualTo(1L);
            assertThat(result.getTargetId()).isEqualTo(100L);
            assertThat(result.getContent()).isEqualTo("Great exam!");
            assertThat(result.getTargetType()).isEqualTo(CommentTargetType.ONLINE_EXAM);
            assertThat(result.getParentId()).isNull();
            verify(repo).save(any(Comment.class));
        }

        @Test
        @DisplayName("authenticated user id overrides request user id")
        void authenticatedUserIdOverridesRequestUserId() {
            CommentRequest req = makeRequest(1L, 100L, null, "Identity-safe write");
            when(securityUtils.getCurrentUserId()).thenReturn(Optional.of(77L));
            when(repo.save(any(Comment.class))).thenAnswer(invocation -> {
                Comment saved = invocation.getArgument(0);
                saved.setId(88L);
                return saved;
            });

            Comment result = service.create(req);

            assertThat(result.getId()).isEqualTo(88L);
            assertThat(result.getUserId()).isEqualTo(77L);
        }

        @Test
        @DisplayName("with parent: creates reply when parent exists and level < 3")
        void createsReplyWhenParentExistsAndLevelBelowThree() {
            Comment parent = makeComment(5L, 1L, 100L, null, "Parent comment", false);

            CommentRequest req = makeRequest(2L, 100L, 5L, "This is a reply");
            // level 1 (parent) + 1 = level 2, so < 3 → allowed
            when(repo.findById(5L)).thenReturn(Optional.of(parent));
            when(repo.save(any(Comment.class))).thenAnswer(invocation -> {
                Comment saved = invocation.getArgument(0);
                saved.setId(20L);
                return saved;
            });

            Comment result = service.create(req);

            assertThat(result.getParentId()).isEqualTo(5L);
            assertThat(result.getReplyToUserId()).isEqualTo(1L);
            verify(repo).findById(5L);
            verify(repo).save(any(Comment.class));
        }

        @Test
        @DisplayName("with parent at level 3: clamps to level 3 thread (parent becomes level 2 ancestor)")
        void clampsParentWhenRequestedReplyWouldExceedLevelThree() {
            // Chain: great-grandparent (L1) → grandparent (L2) → parent (L3)
            // Reply to L3 should still be created, but attached to L2 to keep max depth 3.
            Comment greatGrandparent = makeComment(1L, 1L, 100L, null, "Great-grandparent", false);
            Comment grandparent = makeComment(2L, 2L, 100L, 1L, "Grandparent", false);
            Comment parent = makeComment(3L, 3L, 100L, 2L, "Parent", false);

            CommentRequest req = makeRequest(4L, 100L, 3L, "Too deep reply");
            when(repo.findById(3L)).thenReturn(Optional.of(parent));
            when(repo.findById(2L)).thenReturn(Optional.of(grandparent));
            when(repo.findById(1L)).thenReturn(Optional.of(greatGrandparent));
            when(repo.save(any(Comment.class))).thenAnswer(invocation -> {
                Comment saved = invocation.getArgument(0);
                saved.setId(30L);
                return saved;
            });

            Comment result = service.create(req);

            assertThat(result.getId()).isEqualTo(30L);
            assertThat(result.getParentId()).isEqualTo(2L);
            assertThat(result.getReplyToUserId()).isEqualTo(3L);
            verify(repo).save(any(Comment.class));
        }

        @Test
        @DisplayName("with non-existent parent: throws NoSuchElementException")
        void throwsWhenParentDoesNotExist() {
            CommentRequest req = makeRequest(1L, 100L, 999L, "Reply to nothing");
            when(repo.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.create(req))
                    .isInstanceOf(NoSuchElementException.class);

            verify(repo, never()).save(any(Comment.class));
        }

        @Test
        @DisplayName("throws IllegalArgumentException when targetId is not positive")
        void throwsWhenTargetIdIsNotPositive() {
            CommentRequest req = makeRequest(1L, 0L, null, "Invalid target");

            assertThatThrownBy(() -> service.create(req))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("targetId must be positive");

            verify(repo, never()).save(any(Comment.class));
        }
    }

    // ========================================================================
    // NESTED: getByExam
    // ========================================================================

    @Nested
    @DisplayName("getByExam()")
    class GetByExamTests {

        private static final Long EXAM_ID = 100L;

        @Test
        @DisplayName("returns empty list when no comments")
        void returnsEmptyListWhenNoComments() {
            when(repo.findByTargetTypeAndTargetId(CommentTargetType.ONLINE_EXAM, EXAM_ID))
                    .thenReturn(List.of());
            when(securityUtils.getCurrentUserId()).thenReturn(Optional.empty());

            List<CommentResponse> result = service.getByExam(EXAM_ID);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("returns root comments with nested replies")
        void returnsRootCommentsWithNestedReplies() {
            Comment root = makeComment(1L, 10L, EXAM_ID, null, "Root comment", false);
            Comment reply = makeComment(2L, 11L, EXAM_ID, 1L, "Reply comment", false);
            reply.setReplyToUserId(10L);
            List<CommentVote> votes = new ArrayList<>();
            votes.add(vote(100L, 1L, VoteType.UP));
            votes.add(vote(101L, 1L, VoteType.UP));
            votes.add(vote(102L, 1L, VoteType.UP));
            votes.add(vote(103L, 1L, VoteType.UP));
            votes.add(vote(104L, 1L, VoteType.UP));
            votes.add(vote(105L, 1L, VoteType.DOWN));
            votes.add(vote(106L, 1L, VoteType.DOWN));
            votes.add(vote(107L, 2L, VoteType.UP));

            when(repo.findByTargetTypeAndTargetId(CommentTargetType.ONLINE_EXAM, EXAM_ID))
                    .thenReturn(List.of(root, reply));
            when(securityUtils.getCurrentUserId()).thenReturn(Optional.empty());
            when(voteRepo.findByCommentIdIn(List.of(1L, 2L))).thenReturn(votes);
            when(authUserLookupClient.findProfilesByUserIds(any()))
                    .thenReturn(Map.of(
                            10L, new ResolvedUserProfile("Teacher One", "/api/v1/auth/users/10/avatar"),
                            11L, new ResolvedUserProfile("Student Two", null)));

            List<CommentResponse> result = service.getByExam(EXAM_ID);

            assertThat(result).hasSize(1);
            CommentResponse rootRes = result.get(0);
            assertThat(rootRes.getId()).isEqualTo(1L);
            assertThat(rootRes.getAuthorName()).isEqualTo("Teacher One");
            assertThat(rootRes.getAuthorAvatarUrl()).isEqualTo("/api/v1/auth/users/10/avatar");
            assertThat(rootRes.getUpvotes()).isEqualTo(5);
            assertThat(rootRes.getDownvotes()).isEqualTo(2);
            assertThat(rootRes.getReplies()).hasSize(1);
            assertThat(rootRes.getReplies().get(0).getId()).isEqualTo(2L);
            assertThat(rootRes.getReplies().get(0).getAuthorName()).isEqualTo("Student Two");
            assertThat(rootRes.getReplies().get(0).getReplyToAuthorName()).isEqualTo("Teacher One");
            assertThat(rootRes.getReplies().get(0).getReplyToAuthorAvatarUrl()).isEqualTo("/api/v1/auth/users/10/avatar");
        }

        @Test
        @DisplayName("handles orphan reply when parent is missing: treats orphan as root")
        void handlesOrphanReplyAsRootWhenParentMissing() {
            Comment orphanReply = makeComment(77L, 11L, EXAM_ID, 999L, "Orphan reply", false);

            when(repo.findByTargetTypeAndTargetId(CommentTargetType.ONLINE_EXAM, EXAM_ID))
                    .thenReturn(List.of(orphanReply));
            when(securityUtils.getCurrentUserId()).thenReturn(Optional.empty());
 when(voteRepo.findByCommentIdIn(List.of(77L))).thenReturn(List.of());

            List<CommentResponse> result = service.getByExam(EXAM_ID);

            assertThat(result).hasSize(1);
            assertThat(result.get(0).getId()).isEqualTo(77L);
            assertThat(result.get(0).getReplies()).isEmpty();
        }

        @Test
        @DisplayName("computes upvotes/downvotes correctly via voteRepo")
        void computesUpvotesAndDownvotesCorrectly() {
            Comment comment = makeComment(7L, 5L, EXAM_ID, null, "Voted comment", false);
            List<CommentVote> votes = new ArrayList<>();
            for (int i = 0; i < 42; i++) {
                votes.add(vote(1000L + i, 7L, VoteType.UP));
            }
            for (int i = 0; i < 7; i++) {
                votes.add(vote(2000L + i, 7L, VoteType.DOWN));
            }

            when(repo.findByTargetTypeAndTargetId(CommentTargetType.ONLINE_EXAM, EXAM_ID))
                    .thenReturn(List.of(comment));
            when(securityUtils.getCurrentUserId()).thenReturn(Optional.empty());
            when(voteRepo.findByCommentIdIn(List.of(7L))).thenReturn(votes);

            List<CommentResponse> result = service.getByExam(EXAM_ID);

            assertThat(result.get(0).getUpvotes()).isEqualTo(42);
            assertThat(result.get(0).getDownvotes()).isEqualTo(7);
        }

        @Test
        @DisplayName("sets userVote correctly when user is authenticated")
        void setsUserVoteWhenUserAuthenticated() {
            Comment comment = makeComment(9L, 5L, EXAM_ID, null, "User voted comment", false);
            List<CommentVote> votes = List.of(
                    vote(99L, 9L, VoteType.UP),
                    vote(110L, 9L, VoteType.UP));

            when(repo.findByTargetTypeAndTargetId(CommentTargetType.ONLINE_EXAM, EXAM_ID))
                    .thenReturn(List.of(comment));
            when(securityUtils.getCurrentUserId()).thenReturn(Optional.of(99L));
            when(voteRepo.findByCommentIdIn(List.of(9L))).thenReturn(votes);

            List<CommentResponse> result = service.getByExam(EXAM_ID);

            assertThat(result.get(0).getUserVote()).isEqualTo(VoteType.UP);
        }

        @Test
        @DisplayName("handles anonymous user: no userVote set")
        void handlesAnonymousUserNoUserVoteSet() {
            Comment comment = makeComment(11L, 5L, EXAM_ID, null, "Anonymous comment", false);

            when(repo.findByTargetTypeAndTargetId(CommentTargetType.ONLINE_EXAM, EXAM_ID))
                    .thenReturn(List.of(comment));
            when(securityUtils.getCurrentUserId()).thenReturn(Optional.empty());
 when(voteRepo.findByCommentIdIn(List.of(11L))).thenReturn(List.of());

            List<CommentResponse> result = service.getByExam(EXAM_ID);

            // Default in CommentResponse is NONE
            assertThat(result.get(0).getUserVote()).isEqualTo(VoteType.NONE);
        }

        @Test
        @DisplayName("computes nested reply counts and nulls unresolved author names")
        void computesNestedReplyCountsAndNullsUnresolvedAuthorNames() {
            Comment root = makeComment(1L, 10L, EXAM_ID, null, "Root", false);
            Comment child = makeComment(2L, 11L, EXAM_ID, 1L, "Child", false);
            child.setReplyToUserId(10L);
            Comment grandChild = makeComment(3L, 12L, EXAM_ID, 2L, "Grand child", false);
            grandChild.setReplyToUserId(11L);

            when(repo.findByTargetTypeAndTargetId(CommentTargetType.ONLINE_EXAM, EXAM_ID))
                    .thenReturn(List.of(root, child, grandChild));
            when(securityUtils.getCurrentUserId()).thenReturn(Optional.empty());
 when(voteRepo.findByCommentIdIn(List.of(1L, 2L, 3L))).thenReturn(List.of());
            when(authUserLookupClient.findProfilesByUserIds(any()))
                    .thenReturn(Map.of(
                            10L, new ResolvedUserProfile("Teacher", null),
                            11L, new ResolvedUserProfile("   ", null),
                            12L, new ResolvedUserProfile("Student", "/api/v1/auth/users/12/avatar")));

            List<CommentResponse> result = service.getByExam(EXAM_ID);

            assertThat(result).hasSize(1);
            CommentResponse rootResponse = result.get(0);
            CommentResponse childResponse = rootResponse.getReplies().get(0);
            CommentResponse grandChildResponse = childResponse.getReplies().get(0);

            assertThat(rootResponse.getReplyCount()).isEqualTo(1);
            assertThat(childResponse.getReplyCount()).isEqualTo(1);
            assertThat(grandChildResponse.getReplyCount()).isEqualTo(0);

            assertThat(childResponse.getAuthorName()).isNull();
            assertThat(childResponse.getReplyToAuthorName()).isEqualTo("Teacher");
            assertThat(grandChildResponse.getAuthorName()).isEqualTo("Student");
            assertThat(grandChildResponse.getAuthorAvatarUrl()).isEqualTo("/api/v1/auth/users/12/avatar");
            assertThat(grandChildResponse.getReplyToAuthorName()).isNull();
        }
    }

    // ========================================================================
    // NESTED: vote
    // ========================================================================

    @Nested
    @DisplayName("vote()")
    class VoteTests {

        private static final Long COMMENT_ID = 7L;
        private static final Long USER_ID = 42L;

        @Test
        @DisplayName("first vote UP: creates CommentVote, returns comment with upvotes=1")
        void firstVoteUpCreatesVoteAndReturnsCorrectCounts() {
            Comment comment = makeComment(COMMENT_ID, 1L, 100L, null, "Test comment", false);
            CommentVoteRequest req = voteReq(VoteType.UP);

            when(securityUtils.getCurrentUserId()).thenReturn(Optional.of(USER_ID));
            when(voteRepo.findByUserIdAndCommentId(USER_ID, COMMENT_ID)).thenReturn(Optional.empty());
            when(voteRepo.save(any(CommentVote.class))).thenAnswer(inv -> {
                CommentVote v = inv.getArgument(0);
                v.setId(1L);
                return v;
            });
            when(repo.findById(COMMENT_ID)).thenReturn(Optional.of(comment));
            when(voteRepo.countByCommentIdAndVoteType(COMMENT_ID, VoteType.UP)).thenReturn(1L);
            when(voteRepo.countByCommentIdAndVoteType(COMMENT_ID, VoteType.DOWN)).thenReturn(0L);
            when(repo.countByParentId(COMMENT_ID)).thenReturn(0);
            when(authUserLookupClient.findProfilesByUserIds(any()))
                    .thenReturn(Map.of(1L, new ResolvedUserProfile("Teacher One", null)));

            CommentResponse result = service.vote(COMMENT_ID, req);

            assertThat(result.getUpvotes()).isEqualTo(1);
            assertThat(result.getDownvotes()).isEqualTo(0);
            assertThat(result.getUserVote()).isEqualTo(VoteType.UP);
            verify(voteRepo).save(any(CommentVote.class));
        }

        @Test
        @DisplayName("first vote DOWN: creates CommentVote, returns comment with downvotes=1")
        void firstVoteDownCreatesVoteAndReturnsCorrectCounts() {
            Comment comment = makeComment(COMMENT_ID, 1L, 100L, null, "Test comment", false);
            CommentVoteRequest req = voteReq(VoteType.DOWN);

            when(securityUtils.getCurrentUserId()).thenReturn(Optional.of(USER_ID));
            when(voteRepo.findByUserIdAndCommentId(USER_ID, COMMENT_ID)).thenReturn(Optional.empty());
            when(voteRepo.save(any(CommentVote.class))).thenAnswer(inv -> {
                CommentVote v = inv.getArgument(0);
                v.setId(1L);
                return v;
            });
            when(repo.findById(COMMENT_ID)).thenReturn(Optional.of(comment));
            when(voteRepo.countByCommentIdAndVoteType(COMMENT_ID, VoteType.UP)).thenReturn(0L);
            when(voteRepo.countByCommentIdAndVoteType(COMMENT_ID, VoteType.DOWN)).thenReturn(1L);
            when(repo.countByParentId(COMMENT_ID)).thenReturn(0);
            when(authUserLookupClient.findProfilesByUserIds(any()))
                    .thenReturn(Map.of(1L, new ResolvedUserProfile("Teacher One", null)));

            CommentResponse result = service.vote(COMMENT_ID, req);

            assertThat(result.getUpvotes()).isEqualTo(0);
            assertThat(result.getDownvotes()).isEqualTo(1);
            assertThat(result.getUserVote()).isEqualTo(VoteType.DOWN);
        }

        @Test
        @DisplayName("toggle: vote same type removes vote (NONE), counts return to 0")
        void toggleSameTypeRemovesVote() {
            Comment comment = makeComment(COMMENT_ID, 1L, 100L, null, "Test comment", false);
            CommentVote existingVote = new CommentVote();
            existingVote.setId(5L);
            existingVote.setUserId(USER_ID);
            existingVote.setCommentId(COMMENT_ID);
            existingVote.setVoteType(VoteType.UP);
            CommentVoteRequest req = voteReq(VoteType.UP);

            when(securityUtils.getCurrentUserId()).thenReturn(Optional.of(USER_ID));
            when(voteRepo.findByUserIdAndCommentId(USER_ID, COMMENT_ID)).thenReturn(Optional.of(existingVote));
            when(voteRepo.save(any(CommentVote.class))).thenReturn(existingVote);
            when(repo.findById(COMMENT_ID)).thenReturn(Optional.of(comment));
            when(voteRepo.countByCommentIdAndVoteType(COMMENT_ID, VoteType.UP)).thenReturn(0L);
            when(voteRepo.countByCommentIdAndVoteType(COMMENT_ID, VoteType.DOWN)).thenReturn(0L);
            when(repo.countByParentId(COMMENT_ID)).thenReturn(0);
            when(authUserLookupClient.findProfilesByUserIds(any()))
                    .thenReturn(Map.of(1L, new ResolvedUserProfile("Teacher One", null)));

            CommentResponse result = service.vote(COMMENT_ID, req);

            assertThat(result.getUpvotes()).isEqualTo(0);
            assertThat(result.getUserVote()).isEqualTo(VoteType.NONE);
        }

        @Test
        @DisplayName("change vote: DOWN then change to UP, old deleted, new created, counts update")
        void changeVoteDeletesOldAndCreatesNew() {
            Comment comment = makeComment(COMMENT_ID, 1L, 100L, null, "Test comment", false);
            CommentVote existingVote = new CommentVote();
            existingVote.setId(5L);
            existingVote.setUserId(USER_ID);
            existingVote.setCommentId(COMMENT_ID);
            existingVote.setVoteType(VoteType.DOWN);
            CommentVoteRequest req = voteReq(VoteType.UP);

            when(securityUtils.getCurrentUserId()).thenReturn(Optional.of(USER_ID));
            when(voteRepo.findByUserIdAndCommentId(USER_ID, COMMENT_ID)).thenReturn(Optional.of(existingVote));
            when(voteRepo.save(any(CommentVote.class))).thenReturn(existingVote);
            when(repo.findById(COMMENT_ID)).thenReturn(Optional.of(comment));
            when(voteRepo.countByCommentIdAndVoteType(COMMENT_ID, VoteType.UP)).thenReturn(1L);
            when(voteRepo.countByCommentIdAndVoteType(COMMENT_ID, VoteType.DOWN)).thenReturn(0L);
            when(repo.countByParentId(COMMENT_ID)).thenReturn(0);
            when(authUserLookupClient.findProfilesByUserIds(any()))
                    .thenReturn(Map.of(1L, new ResolvedUserProfile("Teacher One", null)));

            CommentResponse result = service.vote(COMMENT_ID, req);

            assertThat(result.getUpvotes()).isEqualTo(1);
            assertThat(result.getDownvotes()).isEqualTo(0);
            assertThat(result.getUserVote()).isEqualTo(VoteType.UP);
            // existingVote was updated in-place (VoteType changed to UP)
            assertThat(existingVote.getVoteType()).isEqualTo(VoteType.UP);
        }

        @Test
        @DisplayName("unauthenticated: throws RuntimeException 'User not authenticated'")
        void throwsWhenUserNotAuthenticated() {
            CommentVoteRequest req = voteReq(VoteType.UP);
            when(securityUtils.getCurrentUserId()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.vote(COMMENT_ID, req))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("User not authenticated");

            verify(voteRepo, never()).save(any(CommentVote.class));
        }

        @Test
        @DisplayName("non-existent comment: throws NoSuchElementException")
        void throwsWhenCommentDoesNotExist() {
            CommentVoteRequest req = voteReq(VoteType.UP);
            when(securityUtils.getCurrentUserId()).thenReturn(Optional.of(USER_ID));
            when(voteRepo.findByUserIdAndCommentId(USER_ID, COMMENT_ID)).thenReturn(Optional.empty());
            when(repo.findById(COMMENT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.vote(COMMENT_ID, req))
                    .isInstanceOf(NoSuchElementException.class);
        }
    }

    // ========================================================================
    // NESTED: pin
    // ========================================================================

    @Nested
    @DisplayName("pin()")
    class PinTests {

        @Test
        @DisplayName("pin comment (pinned=true)")
        void pinsCommentSuccessfully() {
            Comment original = makeComment(1L, 1L, 100L, null, "Comment to pin", false);
            Comment updated = makeComment(1L, 1L, 100L, null, "Comment to pin", true);

            CommentPinRequest req = new CommentPinRequest();
            req.setPinned(true);

            when(repo.findById(1L)).thenReturn(Optional.of(original));
            when(repo.save(any(Comment.class))).thenReturn(updated);
            when(repo.countByParentId(1L)).thenReturn(0);
            when(authUserLookupClient.findProfilesByUserIds(any()))
                    .thenReturn(Map.of(1L, new ResolvedUserProfile("Teacher One", null)));

            CommentResponse result = service.pin(1L, req);

            assertThat(result.isPinned()).isTrue();
            verify(repo).save(any(Comment.class));
        }

        @Test
        @DisplayName("unpin comment (pinned=false)")
        void unpinsCommentSuccessfully() {
            Comment original = makeComment(2L, 1L, 100L, null, "Comment to unpin", true);
            Comment updated = makeComment(2L, 1L, 100L, null, "Comment to unpin", false);

            CommentPinRequest req = new CommentPinRequest();
            req.setPinned(false);

            when(repo.findById(2L)).thenReturn(Optional.of(original));
            when(repo.save(any(Comment.class))).thenReturn(updated);
            when(repo.countByParentId(2L)).thenReturn(3);
            when(authUserLookupClient.findProfilesByUserIds(any()))
                    .thenReturn(Map.of(1L, new ResolvedUserProfile("Teacher One", null)));

            CommentResponse result = service.pin(2L, req);

            assertThat(result.isPinned()).isFalse();
            verify(repo).save(any(Comment.class));
        }

        @Test
        @DisplayName("non-existent comment: throws NoSuchElementException")
        void throwsWhenCommentDoesNotExist() {
            CommentPinRequest req = new CommentPinRequest();
            req.setPinned(true);
            when(repo.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.pin(999L, req))
                    .isInstanceOf(NoSuchElementException.class);

            verify(repo, never()).save(any(Comment.class));
        }
    }

    // ========================================================================
    // NESTED: getLevel (private helper — tested indirectly via create)
    // ========================================================================

    @Nested
    @DisplayName("getLevel() — tested indirectly via create()")
    class GetLevelTests {

        @Test
        @DisplayName("level 1: comment has no parent → getLevel never called, create succeeds")
        void levelOneWhenNoParent() {
            CommentRequest req = makeRequest(1L, 100L, null, "Top-level");
            when(repo.save(any(Comment.class))).thenAnswer(inv -> {
                Comment c = inv.getArgument(0);
                c.setId(1L);
                return c;
            });

            Comment result = service.create(req);
            assertThat(result).isNotNull();
            assertThat(result.getParentId()).isNull();
            // getLevel is never invoked when parentId is null
        }

        @Test
        @DisplayName("parent at level 3 (3-chain): create succeeds and clamps to level 2 ancestor")
        void levelTwoWhenParentHasGrandparent() {
            // Chain: great-grandparent (L1) → grandparent (L2) → parent (L3)
            // parent is at level 3, so a reply to it is attached under level 2.
            Comment greatGrandparent = makeComment(1L, 1L, 100L, null, "Great-grandparent", false);
            Comment grandparent = makeComment(2L, 2L, 100L, 1L, "Grandparent", false);
            Comment parent = makeComment(3L, 3L, 100L, 2L, "Parent", false);

            when(repo.findById(3L)).thenReturn(Optional.of(parent));
            when(repo.findById(2L)).thenReturn(Optional.of(grandparent));
            when(repo.findById(1L)).thenReturn(Optional.of(greatGrandparent));
            when(repo.save(any(Comment.class))).thenAnswer(inv -> {
                Comment c = inv.getArgument(0);
                c.setId(99L);
                return c;
            });

            CommentRequest req = makeRequest(4L, 100L, 3L, "Would be level 4");
            Comment result = service.create(req);

            assertThat(result.getId()).isEqualTo(99L);
            assertThat(result.getParentId()).isEqualTo(2L);
            assertThat(result.getReplyToUserId()).isEqualTo(3L);
        }

        @Test
        @DisplayName("non-existent parent chain: breaks cleanly and allows reply at level 2")
        void handlesNonExistentParentChainGracefully() {
            // parent exists at L2 (has parentId=999 that doesn't exist)
            // getLevel breaks at broken link → returns 2 → reply is level 3 → allowed
            Comment parent = makeComment(5L, 1L, 100L, 999L, "Parent with broken chain", false);

            when(repo.findById(5L)).thenReturn(Optional.of(parent));
            when(repo.findById(999L)).thenReturn(Optional.empty()); // grandparent gone
            when(repo.save(any(Comment.class))).thenAnswer(inv -> {
                Comment c = inv.getArgument(0);
                c.setId(10L);
                return c;
            });

            CommentRequest req = makeRequest(2L, 100L, 5L, "Still allowed as level 3");
            Comment result = service.create(req);
            assertThat(result.getParentId()).isEqualTo(5L);
        }
    }

    @Test
    @DisplayName("toResponse enriches author metadata for created comment")
    void toResponseEnrichesAuthorMetadata() {
        Comment comment = makeComment(77L, 5L, 100L, null, "Fresh comment", false);
        when(repo.countByParentId(77L)).thenReturn(0);
        when(authUserLookupClient.findProfilesByUserIds(any()))
                .thenReturn(Map.of(5L, new ResolvedUserProfile("Fresh Author", "/api/v1/auth/users/5/avatar")));

        CommentResponse response = service.toResponse(comment);

        assertThat(response.getAuthorName()).isEqualTo("Fresh Author");
        assertThat(response.getAuthorAvatarUrl()).isEqualTo("/api/v1/auth/users/5/avatar");
        assertThat(response.getReplyCount()).isZero();
    }
}
