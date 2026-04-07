package com.exam_bank.community_service.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.exam_bank.community_service.dto.CommentRequest;
import com.exam_bank.community_service.dto.CommentResponse;
import com.exam_bank.community_service.entity.Comment;
import com.exam_bank.community_service.entity.CommentTargetType;
import com.exam_bank.community_service.repository.CommentRepository;

@Service
public class CommentService {

    @Autowired
    private CommentRepository repo;

    public Comment create(CommentRequest req) {

        Comment c = new Comment();
        c.setUserId(req.getUserId());
        c.setTargetType(CommentTargetType.ONLINE_EXAM);
        c.setTargetId(req.getTargetId());
        c.setContent(req.getContent());

        if (req.getParentId() != null) {

            Comment parent = repo.findById(req.getParentId()).orElseThrow();

            int level = getLevel(parent);

            if (level >= 3) {
                throw new RuntimeException("Max 3 tầng");
            }

            c.setParentId(parent.getId());
        }

        return repo.save(c);
    }

    private int getLevel(Comment c) {
        int level = 1;

        while (c.getParentId() != null) {
            c = repo.findById(c.getParentId()).orElse(null);
            if (c == null) break;
            level++;
        }

        return level;
    }

    public List<CommentResponse> getByExam(Long examId) {

        List<Comment> list =
                repo.findByTargetTypeAndTargetId(CommentTargetType.ONLINE_EXAM, examId);

        Map<Long, CommentResponse> map = new HashMap<>();
        List<CommentResponse> roots = new ArrayList<>();

        for (Comment c : list) {
            map.put(c.getId(), new CommentResponse(c));
        }

        for (Comment c : list) {
            CommentResponse res = map.get(c.getId());

            if (c.getParentId() == null) {
                roots.add(res);
            } else {
                map.get(c.getParentId()).getReplies().add(res);
            }
        }

        return roots;
    }
}