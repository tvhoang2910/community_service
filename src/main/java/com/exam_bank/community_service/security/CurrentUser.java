package com.exam_bank.community_service.security;

public record CurrentUser(Long userId, String email, Role role) {
}
