package com.exam_bank.community_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "comments", indexes = {
        @Index(name = "idx_comments_user_id", columnList = "user_id"),
        @Index(name = "idx_comments_target_type_target_id", columnList = "target_type, target_id"),
        @Index(name = "idx_comments_parent_id", columnList = "parent_id")
})
public class Comment extends BaseEntity {

    @NotNull
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 30)
    private CommentTargetType targetType;

    @NotNull
    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @NotBlank
    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "upvotes", nullable = false, columnDefinition = "int default 0")
    private int upvotes = 0;

    @Column(name = "downvotes", nullable = false, columnDefinition = "int default 0")
    private int downvotes = 0;

    @Column(name = "pinned", nullable = false, columnDefinition = "boolean default false")
    private boolean pinned = false;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(name = "reply_to_user_id")
    private Long replyToUserId;
}
