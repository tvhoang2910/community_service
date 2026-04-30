package com.exam_bank.community_service.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ExamRatingSummaryResponse {

    private Long examId;
    private double averageRating;
    private long ratingCount;
    private Integer userRating;
}