package com.sprint.mission.discodeit.exception.storage;

import com.sprint.mission.discodeit.exception.DiscodeitException;
import com.sprint.mission.discodeit.exception.ErrorCode;

import java.util.Map;

public abstract class StorageException extends DiscodeitException {
    protected StorageException(ErrorCode errorCode) {
        super(errorCode);
    }

    protected StorageException(ErrorCode errorCode, Map<String, Object> details) {
        super(errorCode, details);
    }
}
