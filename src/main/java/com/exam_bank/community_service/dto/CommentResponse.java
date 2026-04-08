package com.exam_bank.community_service.dto;

import java.util.ArrayList;
import java.util.List;

import com.exam_bank.community_service.entity.Comment;
import com.exam_bank.community_service.entity.VoteType;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CommentResponse {

    private Long id;
    private String content;
    private int upvotes;
    private int downvotes;
    private boolean pinned;
    private int replyCount;
    private VoteType userVote = VoteType.NONE;
    private List<CommentResponse> replies = new ArrayList<>();

    public CommentResponse(Comment c) {
        this.id = c.getId();
        this.content = c.getContent();
        this.upvotes = c.getUpvotes();
        this.downvotes = c.getDownvotes();
        this.pinned = c.isPinned();
        this.replyCount = 0;
    }
}
