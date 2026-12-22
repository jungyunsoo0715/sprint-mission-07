package com.sprint.mission.discodeit.exception.storage;

import com.sprint.mission.discodeit.exception.ErrorCode;

import java.util.Map;
import java.util.UUID;

public class StorageFileAlreadyExistsException extends StorageException {
    public StorageFileAlreadyExistsException(UUID binaryContentId) {
        super(ErrorCode.STORAGE_FILE_ALREADY_EXISTS, Map.of("binaryContentId", binaryContentId));
    }
}
