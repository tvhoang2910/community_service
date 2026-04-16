package com.exam_bank.community_service.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.exam_bank.community_service.entity.ExamRating;

public interface ExamRatingRepository extends JpaRepository<ExamRating, Long> {

    List<ExamRating> findByExamId(Long examId);

    List<ExamRating> findByExamIdIn(Collection<Long> examIds);

    Optional<ExamRating> findByUserIdAndExamId(Long userId, Long examId);
}