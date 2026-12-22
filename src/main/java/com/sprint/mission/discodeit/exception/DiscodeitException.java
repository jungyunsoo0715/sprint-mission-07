package com.sprint.mission.discodeit.exception;

import lombok.Getter;

import java.time.Instant;
import java.util.Map;

@Getter
public class DiscodeitException extends RuntimeException {
    private final Instant timestamp;
    private final ErrorCode errorCode;
    // details는 예외가 발생한 상황에 대한 추가 정보를 저장하는 필드
    // 사용자 조회 실패, Map.of("userId", userId)
    // 비공개 채널 수정 시도, Map.of("channelId", channelId)
    private final Map<String, Object> details;

    // @RequiredArgsConstructor보다 생성자를 직접 작성하는 게 적합하다.
    // 부모 클래스에 메시지를 전달하고 발생 시각도 초기화해야 하기 때문이다.

    public DiscodeitException(ErrorCode errorCode) {
        // 추가 정보가 없으면 빈 Map을 전달하면서 자신의 다른 생성자를 호출
        this(errorCode, Map.of());
    }

    public DiscodeitException(ErrorCode errorCode, Map<String, Object> details) {
        // 부모 클래스인 RuntimeException의 생성자를 호출
        super(errorCode.getMessage());
        this.timestamp = Instant.now();
        this.errorCode = errorCode;
        this.details = details;
    }
}
