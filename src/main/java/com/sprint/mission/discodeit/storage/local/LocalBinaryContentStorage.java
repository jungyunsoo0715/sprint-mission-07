package com.sprint.mission.discodeit.storage.local;

import com.sprint.mission.discodeit.dto.data.BinaryContentDto;
import com.sprint.mission.discodeit.storage.BinaryContentStorage;
import jakarta.annotation.PostConstruct;
import com.sprint.mission.discodeit.exception.storage.StorageFileAlreadyExistsException;
import com.sprint.mission.discodeit.exception.storage.StorageFileNotFoundException;
import com.sprint.mission.discodeit.exception.storage.StorageIOException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@ConditionalOnProperty(name = "discodeit.storage.type", havingValue = "local")
@Component
@Slf4j
public class LocalBinaryContentStorage implements BinaryContentStorage {

    private final Path root;

    public LocalBinaryContentStorage(
            @Value("${discodeit.storage.local.root-path}") Path root
    ) {
        this.root = root;
    }

    @PostConstruct
    public void init() {
        if (!Files.exists(root)) {
            try {
                Files.createDirectories(root);
            } catch (IOException e) {
                // 예외가 발생했을 때, 예외의 종류, 원인, 발생 위치, 메소드 호출 경로를 출력하는 메소드
                // e.printStackTrace(); 로그가 같거나 더 좋은 기능을 대신할 수 있다.
                log.error("파일 저장 디렉터리 생성 실패 - 원인={}", e.getClass().getSimpleName());
                throw new StorageIOException(e);
            }
        }
    }

    public UUID put(UUID binaryContentId, byte[] bytes) {
        Path filePath = resolvePath(binaryContentId);
        if (Files.exists(filePath)) {
            log.warn("파일 생성 거절: 파일이 이미 존재합니다 - binaryContentId={}", binaryContentId);
            throw new StorageFileAlreadyExistsException(binaryContentId);
        }
        try (OutputStream outputStream = Files.newOutputStream(filePath)) {
            outputStream.write(bytes);
        } catch (IOException e) {
            throw new StorageIOException(e);
        }
        return binaryContentId;
    }

    public InputStream get(UUID binaryContentId) {
        Path filePath = resolvePath(binaryContentId);
        if (Files.notExists(filePath)) {
            log.warn("파일 조회 거절: 파일이 존재하지 않습니다 - binaryContentId={}", binaryContentId);
            throw new StorageFileNotFoundException(binaryContentId);
        }
        try {
            return Files.newInputStream(filePath);
        } catch (IOException e) {
            // e.printStackTrace();
            throw new StorageIOException(e);
        }
    }

    private Path resolvePath(UUID key) {
        return root.resolve(key.toString());
    }

    @Override
    public ResponseEntity<Resource> download(BinaryContentDto metaData) {
        // 이미 컨트롤러(BinaryContentController)와 get()에서 필요한 로그를 기록 하기 때문에, 이 메서드는 로그를 생성하지 않아도됩니다.
        InputStream inputStream = get(metaData.id());
        Resource resource = new InputStreamResource(inputStream);

        return ResponseEntity
                .status(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + metaData.fileName() + "\"")
                .header(HttpHeaders.CONTENT_TYPE, metaData.contentType())
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(metaData.size()))
                .body(resource);
    }
}
