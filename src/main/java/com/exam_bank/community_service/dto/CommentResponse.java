package com.exam_bank.community_service.dto;

import java.util.ArrayList;
import java.util.List;

import com.exam_bank.community_service.entity.Comment;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CommentResponse {

    private Long id;
    private String content;
    private List<CommentResponse> replies = new ArrayList<>();

    public CommentResponse(Comment c) {
        this.id = c.getId();
        this.content = c.getContent();
    }
}