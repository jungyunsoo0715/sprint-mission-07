package com.sprint.mission.discodeit.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PublicChannelUpdateRequest(
    @Pattern(regexp = "(?sU).*\\S.*", message = "채널 이름은 비워 둘 수 없습니다.")
    @Size(max = 100, message = "채널 이름은 최대 {max}자까지 입력할 수 있습니다.")
    String newName,

    @Size(max = 500, message = "채널 설명은 최대 {max}자까지 입력할 수 있습니다.")
    String newDescription
) {

}
