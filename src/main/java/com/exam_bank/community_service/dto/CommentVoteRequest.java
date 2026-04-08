package com.exam_bank.community_service.dto;

import com.exam_bank.community_service.entity.VoteType;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CommentVoteRequest {

    @NotNull(message = "voteType is required")
    private VoteType voteType;
}
