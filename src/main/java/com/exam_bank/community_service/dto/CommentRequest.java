package com.exam_bank.community_service.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CommentRequest {
    private Long userId;
    private Long targetId;
    private Long parentId;
    private String content;
}