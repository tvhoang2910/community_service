package com.exam_bank.community_service.security;

import com.exam_bank.community_service.entity.Role;

public record CurrentUser(Long userId, String email, Role role) {
}
