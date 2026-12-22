package com.sprint.mission.discodeit.dto.request;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record ReadStatusUpdateRequest(
    @NotNull(message = "마지막으로 읽은 시각을 입력해 주세요.")
    Instant newLastReadAt
) {

}
