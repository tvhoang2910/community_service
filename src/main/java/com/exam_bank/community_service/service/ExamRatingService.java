package com.exam_bank.community_service.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.exam_bank.community_service.dto.ExamRatingRequest;
import com.exam_bank.community_service.dto.ExamRatingSummaryResponse;
import com.exam_bank.community_service.entity.ExamRating;
import com.exam_bank.community_service.exception.UserNotAuthenticatedException;
import com.exam_bank.community_service.repository.ExamRatingRepository;
import com.exam_bank.community_service.security.SecurityUtils;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ExamRatingService {

    private final ExamRatingRepository repo;
    private final SecurityUtils securityUtils;

    @Transactional
    public ExamRatingSummaryResponse rateExam(ExamRatingRequest req) {
        Long userId = securityUtils.getCurrentUserId()
                .orElseThrow(UserNotAuthenticatedException::new);

        ExamRating rating = repo.findByUserIdAndExamId(userId, req.getExamId())
                .orElseGet(ExamRating::new);
        rating.setUserId(userId);
        rating.setExamId(req.getExamId());
        rating.setRating(req.getRating());
        repo.save(rating);

        return getSummary(req.getExamId());
    }

    @Transactional(readOnly = true)
    public ExamRatingSummaryResponse getSummary(Long examId) {
        Long currentUserId = securityUtils.getCurrentUserId().orElse(null);
        return buildSummary(examId, currentUserId, repo.findByExamId(examId));
    }

    @Transactional(readOnly = true)
    public List<ExamRatingSummaryResponse> getSummaries(Collection<Long> examIds) {
        if (examIds == null || examIds.isEmpty()) {
            return List.of();
        }

        Long currentUserId = securityUtils.getCurrentUserId().orElse(null);
        List<ExamRating> ratings = repo.findByExamIdIn(examIds);
        Map<Long, List<ExamRating>> ratingsByExamId = new HashMap<>();
        for (ExamRating rating : ratings) {
            ratingsByExamId.computeIfAbsent(rating.getExamId(), key -> new ArrayList<>()).add(rating);
        }

        List<ExamRatingSummaryResponse> result = new ArrayList<>();
        for (Long examId : examIds) {
            List<ExamRating> examRatings = ratingsByExamId.getOrDefault(examId, List.of());
            result.add(buildSummary(examId, currentUserId, examRatings));
        }
        return result;
    }

    private ExamRatingSummaryResponse buildSummary(Long examId, Long currentUserId, List<ExamRating> ratings) {
        long ratingCount = ratings.size();
        double averageRating = ratingCount == 0
                ? 0.0
                : ratings.stream()
                        .mapToInt(ExamRating::getRating)
                        .average()
                        .orElse(0.0);

        Integer userRating = null;
        if (currentUserId != null) {
            Optional<ExamRating> currentUserRating = ratings.stream()
                    .filter(rating -> currentUserId.equals(rating.getUserId()))
                    .findFirst();
            userRating = currentUserRating.map(ExamRating::getRating).orElse(null);
        }

        return new ExamRatingSummaryResponse(examId, averageRating, ratingCount, userRating);
    }
}