package com.sprint.mission.discodeit.service.basic;

import com.sprint.mission.discodeit.dto.data.BinaryContentDto;
import com.sprint.mission.discodeit.dto.request.BinaryContentCreateRequest;
import com.sprint.mission.discodeit.entity.BinaryContent;
import com.sprint.mission.discodeit.mapper.BinaryContentMapper;
import com.sprint.mission.discodeit.repository.BinaryContentRepository;
import com.sprint.mission.discodeit.service.BinaryContentService;
import com.sprint.mission.discodeit.storage.BinaryContentStorage;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
@Service
@Slf4j
public class BasicBinaryContentService implements BinaryContentService {

    private final BinaryContentRepository binaryContentRepository;
    private final BinaryContentMapper binaryContentMapper;
    private final BinaryContentStorage binaryContentStorage;

    @Transactional
    @Override
    public BinaryContentDto create(BinaryContentCreateRequest request) {
        log.debug("파일 및 파일 메타데이터 생성 메서드 진입");
        String fileName = request.fileName();
        byte[] bytes = request.bytes();
        String contentType = request.contentType();
        BinaryContent binaryContent = new BinaryContent(
                fileName,
                (long) bytes.length,
                contentType
        );
        binaryContentRepository.save(binaryContent);
        // 파일 생성이라는 비즈니스 작업의 중간 과정이므로 info 대신 debug 로그를 사용합니다.
        log.debug("파일 메타데이터 저장 완료 - binaryContentId={}", binaryContent.getId());
        binaryContentStorage.put(binaryContent.getId(), bytes);
        log.info("파일 저장 완료 - binaryContentId={}", binaryContent.getId());
        return binaryContentMapper.toDto(binaryContent);
    }

    @Override
    public BinaryContentDto find(UUID binaryContentId) {
        log.debug("파일 메타데이터 조회 메서드 진입");
        return binaryContentRepository.findById(binaryContentId)
                .map(binaryContentMapper::toDto)
                .orElseThrow(() -> {
                    log.info("파일 메타데이터 조회 거절: 존재하지 않는 파일 메타데이터 - binaryContentId={}", binaryContentId);
                    return new NoSuchElementException(
                            "BinaryContent with id " + binaryContentId + " not found");
                });
    }

    @Override
    public List<BinaryContentDto> findAllByIdIn(List<UUID> binaryContentIds) {
        return binaryContentRepository.findAllById(binaryContentIds).stream()
                .map(binaryContentMapper::toDto)
                .toList();
    }

    @Transactional
    @Override
    public void delete(UUID binaryContentId) {
        log.debug("파일 메타데이터 삭제 메서드 진입");
        if (!binaryContentRepository.existsById(binaryContentId)) {
            log.info("파일 메타데이터 삭제 거절: 존재하지 않는 파일 메타데이터 - binaryContentId={}", binaryContentId);
            throw new NoSuchElementException("BinaryContent with id " + binaryContentId + " not found");
        }
        binaryContentRepository.deleteById(binaryContentId);
        log.info("파일 메타데이터 삭제 완료 - binaryContentId={}", binaryContentId);
    }
}
