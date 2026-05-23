package com.exam_bank.community_service.dto.internal;

import java.util.List;

public record InternalUserProfileBatchRequest(List<Long> userIds) {
}
