package com.exam_bank.community_service.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.springframework.util.StringUtils.hasText;

@Service
@RequiredArgsConstructor
public class AuthUserLookupClient {

    private final UserProfileCacheService userProfileCacheService;

    public Map<Long, String> findDisplayNamesByUserIds(Set<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }

        List<Long> normalizedIds = userIds.stream()
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();
        if (normalizedIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, String> resolvedDisplayNames = new LinkedHashMap<>();
        for (Long userId : normalizedIds) {
            userProfileCacheService.findDisplayName(userId)
                    .filter(value -> hasText(value))
                    .map(value -> value.trim().replaceAll("\\s+", " "))
                    .ifPresent(name -> resolvedDisplayNames.put(userId, name));
        }

        return resolvedDisplayNames;
    }
}
