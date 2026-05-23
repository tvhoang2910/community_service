package com.exam_bank.community_service.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import static org.springframework.util.StringUtils.hasText;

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

        if (req.getTargetId() == null || req.getTargetId() <= 0) {
            throw new IllegalArgumentException("targetId must be positive");
        }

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
        Map<Long, Comment> parentCache = new HashMap<>();
        parentCache.put(requestedParent.getId(), requestedParent);

        Comment cursor = requestedParent;
        int level = getLevel(requestedParent, parentCache);

        while (level > 2 && cursor.getParentId() != null) {
            Comment ancestor = findParent(cursor.getParentId(), parentCache);
            if (ancestor == null) {
                break;
            }

            cursor = ancestor;
            level--;
        }

        return cursor;
    }

    private int getLevel(Comment c, Map<Long, Comment> parentCache) {
        int level = 1;

        while (c.getParentId() != null) {
            c = findParent(c.getParentId(), parentCache);
            if (c == null)
                break;
            level++;
        }

        return level;
    }

    private Comment findParent(Long parentId, Map<Long, Comment> parentCache) {
        if (parentId == null) {
            return null;
        }

        Comment cached = parentCache.get(parentId);
        if (cached != null) {
            return cached;
        }

        Comment loaded = repo.findById(parentId).orElse(null);
        if (loaded != null) {
            parentCache.put(parentId, loaded);
        }
        return loaded;
    }

    public List<CommentResponse> getByExam(Long examId) {

        List<Comment> list = repo.findByTargetTypeAndTargetId(CommentTargetType.ONLINE_EXAM, examId);
        List<Long> commentIds = list.stream()
                .map(Comment::getId)
                .filter(Objects::nonNull)
                .toList();
        List<CommentVote> votes = commentIds.isEmpty()
                ? List.of()
                : voteRepo.findByCommentIdIn(commentIds);
        Map<Long, VoteTotals> voteTotalsByCommentId = buildVoteTotals(votes);

        Map<Long, CommentResponse> map = new LinkedHashMap<>();
        List<CommentResponse> roots = new ArrayList<>();
        Map<Long, ResolvedUserProfile> profilesByUserId = Optional
                .ofNullable(authUserLookupClient.findProfilesByUserIds(collectUniqueUserIds(list)))
                .orElse(Map.of());

        Long currentUserId = securityUtils.getCurrentUserId().orElse(null);
        Map<Long, VoteType> currentUserVotesByCommentId = buildCurrentUserVotes(votes, currentUserId);

        for (Comment c : list) {
            CommentResponse res = new CommentResponse(c);
            applyAuthorProfiles(res, profilesByUserId);
            VoteTotals voteTotals = voteTotalsByCommentId.get(c.getId());
            res.setUpvotes(voteTotals != null ? voteTotals.upvotes : 0);
            res.setDownvotes(voteTotals != null ? voteTotals.downvotes : 0);
            if (currentUserId != null) {
                res.setUserVote(currentUserVotesByCommentId.getOrDefault(c.getId(), VoteType.NONE));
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

    private Map<Long, VoteTotals> buildVoteTotals(List<CommentVote> votes) {
        if (votes == null || votes.isEmpty()) {
            return Map.of();
        }

        Map<Long, VoteTotals> totalsByCommentId = new HashMap<>();
        for (CommentVote vote : votes) {
            if (vote == null || vote.getCommentId() == null) {
                continue;
            }

            VoteTotals totals = totalsByCommentId.computeIfAbsent(vote.getCommentId(), ignored -> new VoteTotals());
            if (VoteType.UP.equals(vote.getVoteType())) {
                totals.upvotes++;
            } else if (VoteType.DOWN.equals(vote.getVoteType())) {
                totals.downvotes++;
            }
        }
        return totalsByCommentId;
    }

    private Map<Long, VoteType> buildCurrentUserVotes(List<CommentVote> votes, Long currentUserId) {
        if (currentUserId == null || votes == null || votes.isEmpty()) {
            return Map.of();
        }

        Map<Long, VoteType> userVotesByCommentId = new HashMap<>();
        for (CommentVote vote : votes) {
            if (vote == null || vote.getCommentId() == null || vote.getUserId() == null) {
                continue;
            }
            if (currentUserId.equals(vote.getUserId())) {
                userVotesByCommentId.put(vote.getCommentId(), vote.getVoteType());
            }
        }
        return userVotesByCommentId;
    }

    private static final class VoteTotals {
        private int upvotes;
        private int downvotes;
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
        Map<Long, ResolvedUserProfile> profilesByUserId = Optional
                .ofNullable(authUserLookupClient.findProfilesByUserIds(collectUniqueUserIds(comment)))
                .orElse(Map.of());
        applyAuthorProfiles(response, profilesByUserId);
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
        Map<Long, ResolvedUserProfile> profilesByUserId = Optional
                .ofNullable(authUserLookupClient.findProfilesByUserIds(collectUniqueUserIds(updated)))
                .orElse(Map.of());
        applyAuthorProfiles(response, profilesByUserId);
        response.setReplyCount(repo.countByParentId(updated.getId()));
        return response;
    }

    public CommentResponse toResponse(Comment comment) {
        CommentResponse response = new CommentResponse(comment);
        Map<Long, ResolvedUserProfile> profilesByUserId = Optional
                .ofNullable(authUserLookupClient.findProfilesByUserIds(collectUniqueUserIds(comment)))
                .orElse(Map.of());
        applyAuthorProfiles(response, profilesByUserId);
        response.setReplyCount(comment.getId() != null ? repo.countByParentId(comment.getId()) : 0);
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

    private void applyAuthorProfiles(CommentResponse response, Map<Long, ResolvedUserProfile> profilesByUserId) {
        ResolvedUserProfile authorProfile = resolveProfile(profilesByUserId, response.getUserId());
        response.setAuthorName(authorProfile != null ? normalizeProfileValue(authorProfile.fullName()) : null);
        response.setAuthorAvatarUrl(authorProfile != null ? normalizeProfileValue(authorProfile.avatarUrl()) : null);

        ResolvedUserProfile replyToProfile = resolveProfile(profilesByUserId, response.getReplyToUserId());
        response.setReplyToAuthorName(replyToProfile != null ? normalizeProfileValue(replyToProfile.fullName()) : null);
        response.setReplyToAuthorAvatarUrl(replyToProfile != null ? normalizeProfileValue(replyToProfile.avatarUrl()) : null);
    }

    private ResolvedUserProfile resolveProfile(Map<Long, ResolvedUserProfile> profilesByUserId, Long userId) {
        if (userId == null || userId <= 0) {
            return null;
        }
        return profilesByUserId.get(userId);
    }

    private String normalizeProfileValue(String value) {
        return hasText(value) ? value.trim().replaceAll("\\s+", " ") : null;
    }

    private void updateReplyCounts(CommentResponse commentResponse) {
        commentResponse.setReplyCount(commentResponse.getReplies().size());
        commentResponse.getReplies().forEach(this::updateReplyCounts);
    }
}
