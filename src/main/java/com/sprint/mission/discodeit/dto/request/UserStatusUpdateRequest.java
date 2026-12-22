package com.sprint.mission.discodeit.dto.request;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record UserStatusUpdateRequest(
    @NotNull(message = "마지막 활동 시각을 입력해 주세요.")
    Instant newLastActiveAt
) {

}
