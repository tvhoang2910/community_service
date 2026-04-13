package com.exam_bank.community_service.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.exam_bank.community_service.entity.CommentVote;
import com.exam_bank.community_service.entity.VoteType;

public interface CommentVoteRepository extends JpaRepository<CommentVote, Long> {

    Optional<CommentVote> findByUserIdAndCommentId(Long userId, Long commentId);

    long countByCommentIdAndVoteType(Long commentId, VoteType voteType);

    List<CommentVote> findByCommentIdIn(List<Long> commentIds);
}