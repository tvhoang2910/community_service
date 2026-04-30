package com.exam_bank.community_service.controller;

import java.util.List;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.exam_bank.community_service.dto.ExamRatingRequest;
import com.exam_bank.community_service.dto.ExamRatingSummaryResponse;
import com.exam_bank.community_service.service.ExamRatingService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/ratings")
@Validated
@RequiredArgsConstructor
public class ExamRatingController {

    private final ExamRatingService service;

    @PostMapping
    public ExamRatingSummaryResponse rate(@Valid @RequestBody ExamRatingRequest req) {
        return service.rateExam(req);
    }

    @GetMapping("/exams/{examId}")
    public ExamRatingSummaryResponse getSummary(@PathVariable Long examId) {
        return service.getSummary(examId);
    }

    @GetMapping("/exams")
    public List<ExamRatingSummaryResponse> getSummaries(@RequestParam(name = "examIds") List<Long> examIds) {
        return service.getSummaries(examIds);
    }
}