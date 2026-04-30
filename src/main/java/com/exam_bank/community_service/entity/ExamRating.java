package com.exam_bank.community_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "exam_ratings", indexes = {
        @Index(name = "idx_exam_ratings_exam_id", columnList = "exam_id"),
        @Index(name = "idx_exam_ratings_user_exam", columnList = "user_id, exam_id", unique = true)
})
public class ExamRating extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "exam_id", nullable = false)
    private Long examId;

    @Column(name = "rating", nullable = false)
    private int rating;
}