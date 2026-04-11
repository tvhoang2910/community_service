package com.exam_bank.community_service.service;

import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import static org.springframework.util.StringUtils.hasText;

@Service
public class UserProfileCacheService {

    private final ConcurrentMap<Long, CachedUserProfile> profileByUserId = new ConcurrentHashMap<>();

    public Optional<String> findDisplayName(Long userId) {
        if (userId == null || userId <= 0) {
            return Optional.empty();
        }

        CachedUserProfile profile = profileByUserId.get(userId);
        if (profile == null || !hasText(profile.fullName())) {
            return Optional.empty();
        }

        return Optional.of(profile.fullName());
    }

    public void upsert(Long userId, String fullName, Boolean premium, String role, Boolean active) {
        if (userId == null || userId <= 0) {
            return;
        }

        String normalizedFullName = hasText(fullName)
                ? fullName.trim().replaceAll("\\s+", " ")
                : null;

        profileByUserId.compute(userId, (key, existing) -> {
            if (existing == null) {
                return new CachedUserProfile(normalizedFullName, premium, role, active != null ? active : Boolean.TRUE);
            }

            String nextFullName = normalizedFullName != null ? normalizedFullName : existing.fullName();
            Boolean nextPremium = premium != null ? premium : existing.premium();
            String nextRole = hasText(role) ? role : existing.role();
            boolean nextActive = active != null ? active : existing.active();
            return new CachedUserProfile(nextFullName, nextPremium, nextRole, nextActive);
        });
    }

    private record CachedUserProfile(String fullName, Boolean premium, String role, boolean active) {
    }
}
