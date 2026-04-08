package com.exam_bank.community_service.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.exam_bank.community_service.entity.Comment;
import com.exam_bank.community_service.entity.CommentTargetType;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    List<Comment> findByTargetTypeAndTargetId(CommentTargetType type, Long id);

    int countByParentId(Long parentId);

}
