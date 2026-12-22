package com.sprint.mission.discodeit.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record MessageCreateRequest(
    @NotNull(message = "메시지 내용을 입력해 주세요. 첨부만 보낼 때는 빈 문자열을 사용해 주세요.")
    String content,

    @NotNull(message = "채널 ID를 입력해 주세요.")
    UUID channelId,

    @NotNull(message = "작성자 ID를 입력해 주세요.")
    UUID authorId
) {

}
