package com.sprint.mission.discodeit.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // User
    USER_NOT_FOUND("사용자를 찾을 수 없습니다."),
    DUPLICATE_USER("이미 존재하는 사용자입니다."),

    // Channel
    CHANNEL_NOT_FOUND("채널을 찾을 수 없습니다."),
    PRIVATE_CHANNEL_UPDATE("비공개 채널은 수정할 수 없습니다."),

    // Message
    MESSAGE_NOT_FOUND("메시지를 찾을 수 없습니다."),

    // Auth
    INVALID_CREDENTIALS("아이디 또는 비밀번호가 일치하지 않습니다."),

    // UserStatus
    USER_STATUS_NOT_FOUND("사용자 상태를 찾을 수 없습니다."),
    DUPLICATE_USER_STATUS("이미 존재하는 사용자 상태입니다."),

    // ReadStatus
    READ_STATUS_NOT_FOUND("읽음 상태를 찾을 수 없습니다."),

    // BinaryContent
    BINARY_CONTENT_NOT_FOUND("파일 정보를 찾을 수 없습니다."),

    // Storage
    STORAGE_FILE_NOT_FOUND("저장된 파일을 찾을 수 없습니다."),
    STORAGE_FILE_ALREADY_EXISTS("이미 존재하는 파일입니다."),
    STORAGE_IO_ERROR("파일 입출력 중 오류가 발생했습니다."),

    // Common
    BAD_REQUEST("잘못된 요청입니다."),
    RESOURCE_NOT_FOUND("요청한 리소스를 찾을 수 없습니다."),
    INTERNAL_SERVER_ERROR("서버 내부 오류가 발생했습니다.");

    private final String message; // ErrorCode.USER_NOT_FOUND.getMessage(); // "사용자를 찾을 수 없습니다."
    // Java의 모든 Enum은 자동으로 java.lang.Enum 클래스를 상속받기 때문에, 이 클래스에 이미 name() 메서드가 정의되어 있다.
    // ErrorCode.USER_NOT_FOUND.name(); // "USER_NOT_FOUND"
}
