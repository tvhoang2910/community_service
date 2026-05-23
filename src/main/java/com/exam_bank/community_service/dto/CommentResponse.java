package com.exam_bank.community_service.dto;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.exam_bank.community_service.entity.Comment;
import com.exam_bank.community_service.entity.VoteType;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CommentResponse {

    private Long id;
    private Long userId;
    private String authorName;
    private String authorAvatarUrl;
    private Long parentId;
    private Long replyToUserId;
    private String replyToAuthorName;
    private String replyToAuthorAvatarUrl;
    private String content;
    private Instant createdAt;
    private int upvotes;
    private int downvotes;
    private boolean pinned;
    private int replyCount;
    private VoteType userVote = VoteType.NONE;
    private List<CommentResponse> replies = new ArrayList<>();

    public CommentResponse(Comment c) {
        this.id = c.getId();
        this.userId = c.getUserId();
        this.parentId = c.getParentId();
        this.replyToUserId = c.getReplyToUserId();
        this.content = c.getContent();
        this.createdAt = c.getCreatedAt();
        this.upvotes = c.getUpvotes();
        this.downvotes = c.getDownvotes();
        this.pinned = c.isPinned();
        this.replyCount = 0;
    }
}
