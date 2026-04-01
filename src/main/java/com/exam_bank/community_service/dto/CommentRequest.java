package com.exam_bank.community_service.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CommentRequest {
    private Long userId;
    private Long targetId;  // exam id
    private Long parentId;  // null nếu comment gốc
    private String content;
}