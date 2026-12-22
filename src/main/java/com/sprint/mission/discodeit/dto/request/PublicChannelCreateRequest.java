package com.sprint.mission.discodeit.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PublicChannelCreateRequest(
    @NotBlank(message = "채널 이름을 입력해 주세요.")
    @Size(max = 100, message = "채널 이름은 최대 {max}자까지 입력할 수 있습니다.")
    String name,

    @Size(max = 500, message = "채널 설명은 최대 {max}자까지 입력할 수 있습니다.")
    String description
) {

}
