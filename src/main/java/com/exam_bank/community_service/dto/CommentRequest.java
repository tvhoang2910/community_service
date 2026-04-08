package com.exam_bank.community_service.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CommentRequest {

    @NotNull(message = "userId is required")
    private Long userId;

    @NotNull(message = "targetId is required")
    private Long targetId;

    private Long parentId;

    @NotNull(message = "content is required")
    @Size(min = 1, max = 2000, message = "content must be between 1 and 2000 characters")
    private String content;
}
