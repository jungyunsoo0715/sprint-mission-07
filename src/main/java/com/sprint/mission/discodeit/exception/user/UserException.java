package com.sprint.mission.discodeit.exception.user;

import com.sprint.mission.discodeit.exception.DiscodeitException;
import com.sprint.mission.discodeit.exception.ErrorCode;

import java.util.Map;

// 도메인별 예외를 분류하는 역할이므로 직접 객체 생성 방지
// UserException은 부모 클래스에 이미 필요한 필드와 초기화 로직이 구현되어 있으므로 전달만 해주면 된다.
public abstract class UserException extends DiscodeitException {
    // 하위 클래스에서 생성자를 호출할 수 있도록 접근 범위 설정
    protected UserException(ErrorCode errorCode) {
        super(errorCode);
    }

    protected UserException(ErrorCode errorCode, Map<String, Object> details) {
        super(errorCode, details);
    }
}
