package com.exam_bank.community_service.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.exam_bank.community_service.dto.CommentPinRequest;
import com.exam_bank.community_service.dto.CommentRequest;
import com.exam_bank.community_service.dto.CommentResponse;
import com.exam_bank.community_service.dto.CommentVoteRequest;
import com.exam_bank.community_service.entity.Comment;
import com.exam_bank.community_service.service.CommentService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/comments")
@Validated
@RequiredArgsConstructor
public class CommentController {

    private final CommentService service;

    @PostMapping
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public CommentResponse create(@Valid @RequestBody CommentRequest req) {
        Comment created = service.create(req);
        return service.toResponse(created);
    }

    @PostMapping("/{id}/vote")
    public CommentResponse vote(
            @PathVariable Long id,
            @Valid @RequestBody CommentVoteRequest req) {
        return service.vote(id, req);
    }

    @PostMapping("/{id}/pin")
    @PreAuthorize("hasAnyRole('ADMIN','CONTRIBUTOR','TEACHER')")
    public CommentResponse pin(
            @PathVariable Long id,
            @Valid @RequestBody CommentPinRequest req) {
        return service.pin(id, req);
    }

    @GetMapping("/exam/{id}")
    public List<CommentResponse> get(@PathVariable Long id) {
        return service.getByExam(id);
    }
}
