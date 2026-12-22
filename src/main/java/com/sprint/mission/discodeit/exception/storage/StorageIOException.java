package com.sprint.mission.discodeit.exception.storage;

import com.sprint.mission.discodeit.exception.ErrorCode;

import java.io.IOException;

public class StorageIOException extends StorageException {
    public StorageIOException(IOException cause) {
        super(ErrorCode.STORAGE_IO_ERROR);
        initCause(cause);
    }
}
