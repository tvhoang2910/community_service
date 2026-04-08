package com.exam_bank.community_service.dto;

import com.exam_bank.community_service.entity.VoteType;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CommentVoteRequest {
    private VoteType voteType;
}
