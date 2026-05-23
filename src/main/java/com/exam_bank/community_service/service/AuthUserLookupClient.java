package com.exam_bank.community_service.service;

import com.exam_bank.community_service.dto.internal.InternalUserProfileBatchRequest;
import com.exam_bank.community_service.dto.internal.InternalUserProfileResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.springframework.util.StringUtils.hasText;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthUserLookupClient {

    private static final ParameterizedTypeReference<List<InternalUserProfileResponse>> PROFILE_LIST_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final UserProfileCacheService userProfileCacheService;

    @Value("${auth.service.base-url:http://localhost:8080}")
    private String authServiceBaseUrl;

    @Value("${auth.service.internal-token:change-me-secret}")
    private String internalToken;

    public Map<Long, ResolvedUserProfile> findProfilesByUserIds(Set<Long> userIds) {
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

        Map<Long, ResolvedUserProfile> resolvedProfiles = new LinkedHashMap<>();
        Set<Long> missingUserIds = new LinkedHashSet<>();

        for (Long userId : normalizedIds) {
            userProfileCacheService.findProfile(userId)
                    .ifPresentOrElse(
                            profile -> resolvedProfiles.put(userId, new ResolvedUserProfile(
                                    normalize(profile.fullName()),
                                    normalize(profile.avatarUrl()))),
                            () -> missingUserIds.add(userId));
        }

        if (!missingUserIds.isEmpty()) {
            for (InternalUserProfileResponse response : fetchMissingProfiles(missingUserIds)) {
                if (response == null || response.userId() == null || response.userId() <= 0) {
                    continue;
                }

                String fullName = normalize(response.fullName());
                String avatarUrl = normalize(response.avatarUrl());

                userProfileCacheService.upsert(
                        response.userId(),
                        fullName,
                        avatarUrl,
                        null,
                        null,
                        null);
                resolvedProfiles.put(response.userId(), new ResolvedUserProfile(fullName, avatarUrl));
            }
        }

        return resolvedProfiles;
    }

    public Map<Long, String> findDisplayNamesByUserIds(Set<Long> userIds) {
        Map<Long, String> resolvedDisplayNames = new LinkedHashMap<>();
        for (Map.Entry<Long, ResolvedUserProfile> entry : findProfilesByUserIds(userIds).entrySet()) {
            if (hasText(entry.getValue().fullName())) {
                resolvedDisplayNames.put(entry.getKey(), entry.getValue().fullName());
            }
        }
        return resolvedDisplayNames;
    }

    private List<InternalUserProfileResponse> fetchMissingProfiles(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty() || !hasText(authServiceBaseUrl) || !hasText(internalToken)) {
            return List.of();
        }

        try {
            List<InternalUserProfileResponse> response = RestClient.builder()
                    .baseUrl(authServiceBaseUrl)
                    .defaultHeader("X-Internal-Token", internalToken)
                    .build()
                    .post()
                    .uri("/internal/users/profiles")
                    .body(new InternalUserProfileBatchRequest(List.copyOf(userIds)))
                    .retrieve()
                    .body(PROFILE_LIST_TYPE);

            return response != null ? response : List.of();
        } catch (RestClientException exception) {
            log.warn("Failed to resolve user profiles from auth_service for {} ids: {}", userIds.size(), exception.getMessage());
            return List.of();
        }
    }

    private String normalize(String value) {
        return hasText(value) ? value.trim().replaceAll("\\s+", " ") : null;
    }
}
