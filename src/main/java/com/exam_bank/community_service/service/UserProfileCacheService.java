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
        return findProfile(userId).map(UserProfileSnapshot::fullName);
    }

    public Optional<UserProfileSnapshot> findProfile(Long userId) {
        if (userId == null || userId <= 0) {
            return Optional.empty();
        }

        CachedUserProfile profile = profileByUserId.get(userId);
        if (profile == null || !hasText(profile.fullName())) {
            return Optional.empty();
        }

        return Optional.of(new UserProfileSnapshot(
                profile.fullName(),
                profile.avatarUrl(),
                profile.premium(),
                profile.role(),
                profile.active()));
    }

    public void upsert(Long userId, String fullName, String avatarUrl, Boolean premium, String role, Boolean active) {
        if (userId == null || userId <= 0) {
            return;
        }

        String normalizedFullName = hasText(fullName)
                ? fullName.trim().replaceAll("\\s+", " ")
                : null;
        String normalizedAvatarUrl = hasText(avatarUrl) ? avatarUrl.trim() : null;

        profileByUserId.compute(userId, (key, existing) -> {
            if (existing == null) {
                return new CachedUserProfile(
                        normalizedFullName,
                        normalizedAvatarUrl,
                        premium,
                        role,
                        active != null ? active : Boolean.TRUE);
            }

            String nextFullName = normalizedFullName != null ? normalizedFullName : existing.fullName();
            String nextAvatarUrl = normalizedAvatarUrl != null ? normalizedAvatarUrl : existing.avatarUrl();
            Boolean nextPremium = premium != null ? premium : existing.premium();
            String nextRole = hasText(role) ? role : existing.role();
            boolean nextActive = active != null ? active : existing.active();
            return new CachedUserProfile(nextFullName, nextAvatarUrl, nextPremium, nextRole, nextActive);
        });
    }

    public record UserProfileSnapshot(String fullName, String avatarUrl, Boolean premium, String role, boolean active) {
    }

    private record CachedUserProfile(String fullName, String avatarUrl, Boolean premium, String role, boolean active) {
    }
}
