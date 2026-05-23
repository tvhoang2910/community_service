package com.exam_bank.community_service.consumer;

import com.exam_bank.community_service.dto.UserProfileSyncMessage;
import com.exam_bank.community_service.service.UserProfileCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserProfileSyncConsumer {

    private final UserProfileCacheService userProfileCacheService;

    @RabbitListener(queues = "${auth.events.user-profile-sync.queue:community.auth.user-profile-sync.queue}")
    public void onUserProfileSync(UserProfileSyncMessage message) {
        if (message == null || message.getUserId() == null || message.getUserId() <= 0) {
            log.warn("Received invalid UserProfileSyncMessage, skipping");
            return;
        }

        userProfileCacheService.upsert(
                message.getUserId(),
                message.getFullName(),
                message.getAvatarUrl(),
                message.getPremium(),
                message.getRole(),
                message.getActive());
        log.debug("Synced community user profile cache for userId={}", message.getUserId());
    }
}
