package com.exam_bank.community_service.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import com.exam_bank.community_service.dto.CommentPinRequest;
import com.exam_bank.community_service.dto.CommentRequest;
import com.exam_bank.community_service.dto.CommentResponse;
import com.exam_bank.community_service.dto.CommentVoteRequest;
import com.exam_bank.community_service.entity.Comment;
import com.exam_bank.community_service.exception.UserNotAuthenticatedException;
import com.exam_bank.community_service.entity.CommentTargetType;
import com.exam_bank.community_service.entity.CommentVote;
import com.exam_bank.community_service.entity.VoteType;
import com.exam_bank.community_service.repository.CommentRepository;
import com.exam_bank.community_service.repository.CommentVoteRepository;
import com.exam_bank.community_service.security.SecurityUtils;

@Service
@RequiredArgsConstructor
public class CommentService {

    private final CommentRepository repo;
    private final CommentVoteRepository voteRepo;
    private final SecurityUtils securityUtils;
    private final AuthUserLookupClient authUserLookupClient;

    public Comment create(CommentRequest req) {

        Optional<Long> authenticatedUserId = Optional.ofNullable(securityUtils.getCurrentUserId())
                .orElse(Optional.empty());

        Comment c = new Comment();
        c.setUserId(authenticatedUserId.orElse(req.getUserId()));
        c.setTargetType(CommentTargetType.ONLINE_EXAM);
        c.setTargetId(req.getTargetId());
        c.setContent(req.getContent());

        if (req.getParentId() != null) {

            Comment requestedParent = repo.findById(req.getParentId()).orElseThrow();
            c.setReplyToUserId(requestedParent.getUserId());

            Comment parentWithinDepthLimit = resolveParentWithinDepthLimit(requestedParent);
            c.setParentId(parentWithinDepthLimit.getId());
        }

        return repo.save(c);
    }

    private Comment resolveParentWithinDepthLimit(Comment requestedParent) {
        Comment cursor = requestedParent;
        int level = getLevel(requestedParent);

        while (level > 2 && cursor.getParentId() != null) {
            Comment ancestor = repo.findById(cursor.getParentId()).orElse(null);
            if (ancestor == null) {
                break;
            }

            cursor = ancestor;
            level--;
        }

        return cursor;
    }

    private int getLevel(Comment c) {
        int level = 1;

        while (c.getParentId() != null) {
            c = repo.findById(c.getParentId()).orElse(null);
            if (c == null)
                break;
            level++;
        }

        return level;
    }

    public List<CommentResponse> getByExam(Long examId) {

        List<Comment> list = repo.findByTargetTypeAndTargetId(CommentTargetType.ONLINE_EXAM, examId);

        Map<Long, CommentResponse> map = new HashMap<>();
        List<CommentResponse> roots = new ArrayList<>();
        Map<Long, String> displayNamesByUserId = Optional
                .ofNullable(authUserLookupClient.findDisplayNamesByUserIds(collectUniqueUserIds(list)))
                .orElse(Map.of());

        Long currentUserId = securityUtils.getCurrentUserId().orElse(null);

        for (Comment c : list) {
            CommentResponse res = new CommentResponse(c);
            applyAuthorNames(res, displayNamesByUserId);
            res.setUpvotes((int) voteRepo.countByCommentIdAndVoteType(c.getId(), VoteType.UP));
            res.setDownvotes((int) voteRepo.countByCommentIdAndVoteType(c.getId(), VoteType.DOWN));
            if (currentUserId != null) {
                Optional<CommentVote> userVote = voteRepo.findByUserIdAndCommentId(currentUserId, c.getId());
                if (userVote.isPresent()) {
                    res.setUserVote(userVote.get().getVoteType());
                }
            }
            map.put(c.getId(), res);
        }

        for (Comment c : list) {
            CommentResponse res = map.get(c.getId());

            if (c.getParentId() == null) {
                roots.add(res);
            } else {
                CommentResponse parent = map.get(c.getParentId());
                if (parent == null) {
                    // Guard against inconsistent data where parent comment was deleted.
                    roots.add(res);
                } else {
                    parent.getReplies().add(res);
                }
            }
        }

        roots.forEach(this::updateReplyCounts);
        return roots;
    }

    public CommentResponse vote(Long commentId, CommentVoteRequest req) {
        Long userId = securityUtils.getCurrentUserId()
                .orElseThrow(UserNotAuthenticatedException::new);

        Optional<CommentVote> existingVote = voteRepo.findByUserIdAndCommentId(userId, commentId);
        CommentVote vote;
        VoteType newVoteType;

        if (existingVote.isPresent()) {
            vote = existingVote.get();
            if (vote.getVoteType().equals(req.getVoteType())) {
                // Toggle to NONE
                newVoteType = VoteType.NONE;
            } else {
                // Change to new type
                newVoteType = req.getVoteType();
            }
        } else {
            vote = new CommentVote();
            vote.setUserId(userId);
            vote.setCommentId(commentId);
            newVoteType = req.getVoteType();
        }

        vote.setVoteType(newVoteType);
        voteRepo.save(vote);

        Comment comment = repo.findById(commentId).orElseThrow();
        CommentResponse response = new CommentResponse(comment);
        Map<Long, String> displayNamesByUserId = Optional
                .ofNullable(authUserLookupClient.findDisplayNamesByUserIds(collectUniqueUserIds(comment)))
                .orElse(Map.of());
        applyAuthorNames(response, displayNamesByUserId);
        response.setUpvotes((int) voteRepo.countByCommentIdAndVoteType(commentId, VoteType.UP));
        response.setDownvotes((int) voteRepo.countByCommentIdAndVoteType(commentId, VoteType.DOWN));
        response.setUserVote(newVoteType);
        response.setReplyCount(repo.countByParentId(commentId));
        return response;
    }

    public CommentResponse pin(Long commentId, CommentPinRequest req) {
        Comment comment = repo.findById(commentId).orElseThrow();
        comment.setPinned(req.isPinned());
        Comment updated = repo.save(comment);
        CommentResponse response = new CommentResponse(updated);
        Map<Long, String> displayNamesByUserId = Optional
                .ofNullable(authUserLookupClient.findDisplayNamesByUserIds(collectUniqueUserIds(updated)))
                .orElse(Map.of());
        applyAuthorNames(response, displayNamesByUserId);
        response.setReplyCount(repo.countByParentId(updated.getId()));
        return response;
    }

    private Set<Long> collectUniqueUserIds(List<Comment> comments) {
        Set<Long> userIds = new LinkedHashSet<>();
        for (Comment comment : comments) {
            appendUserId(userIds, comment.getUserId());
            appendUserId(userIds, comment.getReplyToUserId());
        }
        return userIds;
    }

    private Set<Long> collectUniqueUserIds(Comment comment) {
        Set<Long> userIds = new LinkedHashSet<>();
        appendUserId(userIds, comment.getUserId());
        appendUserId(userIds, comment.getReplyToUserId());
        return userIds;
    }

    private void appendUserId(Set<Long> userIds, Long userId) {
        if (userId != null && userId > 0) {
            userIds.add(userId);
        }
    }

    private void applyAuthorNames(CommentResponse response, Map<Long, String> displayNamesByUserId) {
        response.setAuthorName(resolveDisplayName(displayNamesByUserId, response.getUserId()));
        response.setReplyToAuthorName(resolveDisplayName(displayNamesByUserId, response.getReplyToUserId()));
    }

    private String resolveDisplayName(Map<Long, String> displayNamesByUserId, Long userId) {
        if (userId == null || userId <= 0) {
            return null;
        }

        String displayName = displayNamesByUserId.get(userId);
        if (displayName == null || displayName.isBlank()) {
            return null;
        }
        return displayName;
    }

    private void updateReplyCounts(CommentResponse commentResponse) {
        commentResponse.setReplyCount(commentResponse.getReplies().size());
        commentResponse.getReplies().forEach(this::updateReplyCounts);
    }
}