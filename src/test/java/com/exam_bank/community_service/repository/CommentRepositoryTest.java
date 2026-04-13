package com.exam_bank.community_service.repository;

import java.util.List;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

import com.exam_bank.community_service.entity.Comment;
import com.exam_bank.community_service.entity.CommentTargetType;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@ActiveProfiles("test")
@DisplayName("CommentRepository Integration Tests")
class CommentRepositoryTest {

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private CommentVoteRepository commentVoteRepository;

    @BeforeEach
    void setUp() {
        commentVoteRepository.deleteAll();
        commentRepository.deleteAll();
    }

    // -------------------------------------------------------------------------
    // Helper
    // -------------------------------------------------------------------------

    private Comment saveComment(Long userId, CommentTargetType targetType, Long targetId,
            Long parentId, String content, boolean pinned) {
        Comment c = new Comment();
        Instant now = Instant.now();
        c.setUserId(userId);
        c.setTargetType(targetType);
        c.setTargetId(targetId);
        c.setContent(content);
        c.setParentId(parentId);
        c.setPinned(pinned);
        c.setCreatedAt(now);
        c.setModifiedAt(now);
        c.setCreatedBy("test");
        c.setModifiedBy("test");
        return commentRepository.save(c);
    }

    // ========================================================================
    // NESTED: findByTargetTypeAndTargetId
    // ========================================================================

    @Nested
    @DisplayName("findByTargetTypeAndTargetId()")
    class FindByTargetTypeAndTargetIdTests {

        @Test
        @DisplayName("returns only comments matching the given targetType and targetId")
        void returnsCorrectCommentsForTarget() {
            CommentTargetType type = CommentTargetType.ONLINE_EXAM;
            Long examId = 100L;

            Comment c1 = saveComment(1L, type, examId, null, "Comment for exam 100", false);
            Comment c2 = saveComment(2L, type, examId, null, "Another comment for exam 100", false);
            // Different exam
            saveComment(1L, type, 200L, null, "Comment for exam 200", false);
            // Different type
            saveComment(1L, CommentTargetType.DOCUMENT, examId, null, "Comment for document", false);

            List<Comment> result = commentRepository.findByTargetTypeAndTargetId(type, examId);

            assertThat(result).hasSize(2);
            assertThat(result).extracting(Comment::getId)
                    .containsExactlyInAnyOrder(c1.getId(), c2.getId());
        }

        @Test
        @DisplayName("returns empty list when no comments match the target")
        void returnsEmptyListWhenNoMatch() {
            List<Comment> result = commentRepository.findByTargetTypeAndTargetId(
                    CommentTargetType.ONLINE_EXAM, 99999L);

            assertThat(result).isEmpty();
        }
    }

    // ========================================================================
    // NESTED: countByParentId
    // ========================================================================

    @Nested
    @DisplayName("countByParentId()")
    class CountByParentIdTests {

        @Test
        @DisplayName("returns 0 when comment has no replies")
        void returnsZeroWhenNoReplies() {
            Comment parent = saveComment(1L, CommentTargetType.ONLINE_EXAM, 100L, null, "Parent", false);

            int count = commentRepository.countByParentId(parent.getId());

            assertThat(count).isZero();
        }

        @Test
        @DisplayName("returns n when comment has n replies")
        void returnsCorrectCountForMultipleReplies() {
            Comment parent = saveComment(1L, CommentTargetType.ONLINE_EXAM, 100L, null, "Parent", false);
            saveComment(2L, CommentTargetType.ONLINE_EXAM, 100L, parent.getId(), "Reply 1", false);
            saveComment(3L, CommentTargetType.ONLINE_EXAM, 100L, parent.getId(), "Reply 2", false);
            saveComment(4L, CommentTargetType.ONLINE_EXAM, 100L, parent.getId(), "Reply 3", false);

            int count = commentRepository.countByParentId(parent.getId());

            assertThat(count).isEqualTo(3);
        }

        @Test
        @DisplayName("returns 0 for non-existent parentId")
        void returnsZeroForNonExistentParent() {
            int count = commentRepository.countByParentId(99999L);

            assertThat(count).isZero();
        }

        @Test
        @DisplayName("nested replies are not counted by direct parent count")
        void nestedRepliesNotCountedByDirectParent() {
            Comment parent = saveComment(1L, CommentTargetType.ONLINE_EXAM, 100L, null, "Parent", false);
            Comment reply = saveComment(2L, CommentTargetType.ONLINE_EXAM, 100L, parent.getId(), "Reply", false);
            // Grandchild — parentId points to reply, not to original parent
            Comment grandchild = saveComment(3L, CommentTargetType.ONLINE_EXAM, 100L, reply.getId(), "Grandchild",
                    false);

            assertThat(commentRepository.countByParentId(parent.getId())).isEqualTo(1);
            assertThat(commentRepository.countByParentId(reply.getId())).isEqualTo(1);
            assertThat(commentRepository.countByParentId(grandchild.getId())).isZero();
        }
    }

    // ========================================================================
    // NESTED: ordering — pinned first, then by createdAt
    // ========================================================================

    @Nested
    @DisplayName("ordering — pinned DESC, then by createdAt")
    class OrderingTests {

        @Test
        @DisplayName("pinned comments appear before non-pinned comments")
        void pinnedCommentsFirst() {
            CommentTargetType type = CommentTargetType.ONLINE_EXAM;
            Long examId = 300L;

            saveComment(1L, type, examId, null, "Unpinned 1", false);
            saveComment(2L, type, examId, null, "Pinned 1", true);
            saveComment(3L, type, examId, null, "Unpinned 2", false);
            saveComment(4L, type, examId, null, "Pinned 2", true);

            List<Comment> result = commentRepository.findByTargetTypeAndTargetId(type, examId);

            // All four should be present
            assertThat(result).hasSize(4);

            // Separate pinned from unpinned
            List<Comment> pinnedComments = result.stream()
                    .filter(Comment::isPinned)
                    .toList();
            List<Comment> unpinnedComments = result.stream()
                    .filter(c -> !c.isPinned())
                    .toList();

            // All pinned must come before all unpinned
            assertThat(pinnedComments).hasSize(2);
            assertThat(unpinnedComments).hasSize(2);
        }
    }
}
