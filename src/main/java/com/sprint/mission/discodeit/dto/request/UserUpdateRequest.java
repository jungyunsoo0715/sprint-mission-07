package com.sprint.mission.discodeit.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserUpdateRequest(
    @Pattern(regexp = "(?sU).*\\S.*", message = "사용자 이름은 비워 둘 수 없습니다.")
    @Size(max = 50, message = "사용자 이름은 최대 {max}자까지 입력할 수 있습니다.")
    String newUsername,

    @Email(message = "올바른 이메일 형식으로 입력해 주세요.")
    @Size(min = 1, max = 100, message = "이메일은 {min}자 이상 {max}자 이하로 입력해 주세요.")
    String newEmail,

    @Pattern(regexp = "(?sU).*\\S.*", message = "비밀번호는 비워 둘 수 없습니다.")
    @Size(max = 60, message = "비밀번호는 최대 {max}자까지 입력할 수 있습니다.")
    String newPassword
) {

}
