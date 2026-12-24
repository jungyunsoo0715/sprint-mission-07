package com.sprint.mission.discodeit.service.basic;

import com.sprint.mission.discodeit.dto.data.ChannelDto;
import com.sprint.mission.discodeit.dto.request.PrivateChannelCreateRequest;
import com.sprint.mission.discodeit.dto.request.PublicChannelCreateRequest;
import com.sprint.mission.discodeit.dto.request.PublicChannelUpdateRequest;
import com.sprint.mission.discodeit.entity.Channel;
import com.sprint.mission.discodeit.entity.ChannelType;
import com.sprint.mission.discodeit.entity.ReadStatus;
import com.sprint.mission.discodeit.entity.User;
import com.sprint.mission.discodeit.exception.channel.ChannelNotFoundException;
import com.sprint.mission.discodeit.exception.channel.PrivateChannelUpdateException;
import com.sprint.mission.discodeit.mapper.ChannelMapper;
import com.sprint.mission.discodeit.repository.ChannelRepository;
import com.sprint.mission.discodeit.repository.MessageRepository;
import com.sprint.mission.discodeit.repository.ReadStatusRepository;
import com.sprint.mission.discodeit.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class BasicChannelServiceTest {

    @Mock
    private ChannelRepository channelRepository;
    @Mock
    private ReadStatusRepository readStatusRepository;
    @Mock
    private MessageRepository messageRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ChannelMapper channelMapper;
    @InjectMocks
    private BasicChannelService channelService;

    @Captor
    private ArgumentCaptor<Channel> channelCaptor;
    @Captor
    private ArgumentCaptor<List<ReadStatus>> readStatusesCaptor;

    @Test
    void createPublicChannelSuccess() {
        // given
        PublicChannelCreateRequest request = new PublicChannelCreateRequest("공지", "전체 공지사항");
        ChannelDto expected = new ChannelDto(UUID.randomUUID(), ChannelType.PUBLIC,
                request.name(), request.description(), List.of(), Instant.MIN);
        given(channelMapper.toDto(any(Channel.class))).willReturn(expected);

        // when
        ChannelDto result = channelService.create(request);

        // then
        then(channelRepository).should().save(channelCaptor.capture());
        Channel channel = channelCaptor.getValue();
        assertThat(channel.getType()).isEqualTo(ChannelType.PUBLIC);
        assertThat(channel.getName()).isEqualTo(request.name());
        assertThat(channel.getDescription()).isEqualTo(request.description());
        then(channelMapper).should().toDto(channel);
        assertThat(result).isEqualTo(expected);
        then(readStatusRepository).shouldHaveNoInteractions();
    }

    @Test
    void createPublicChannelFailWhenSaveFails() {
        // given
        PublicChannelCreateRequest request = new PublicChannelCreateRequest("공지", "전체 공지사항");
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("채널 저장 실패");
        given(channelRepository.save(any(Channel.class))).willThrow(failure);

        // when & then
        assertThatThrownBy(() -> channelService.create(request)).isSameAs(failure);
        then(channelMapper).shouldHaveNoInteractions();
    }

    @Test
    void createPrivateChannelSuccess() {
        // given
        PrivateChannelCreateRequest request = new PrivateChannelCreateRequest(
                List.of(UUID.randomUUID(), UUID.randomUUID()));
        User first = new User("first", "first@example.com", "password", null);
        User second = new User("second", "second@example.com", "password", null);
        given(userRepository.findAllById(request.participantIds())).willReturn(List.of(first, second));

        // Mock 저장소에서는 JPA가 생성 시각을 채워 주지 않으므로 저장 시점을 고정한다.
        Instant createdAt = Instant.parse("2026-12-22T00:00:00Z");
        given(channelRepository.save(any(Channel.class))).willAnswer(invocation -> {
            Channel channel = invocation.getArgument(0);
            ReflectionTestUtils.setField(channel, "createdAt", createdAt);
            return channel;
        });

        // when
        channelService.create(request);

        // then
        then(channelRepository).should().save(channelCaptor.capture());
        Channel channel = channelCaptor.getValue();
        assertThat(channel.getType()).isEqualTo(ChannelType.PRIVATE);
        assertThat(channel.getName()).isNull();
        assertThat(channel.getDescription()).isNull();

        then(readStatusRepository).should().saveAll(readStatusesCaptor.capture());
        List<ReadStatus> statuses = readStatusesCaptor.getValue();
        assertThat(statuses).extracting(ReadStatus::getUser).containsExactlyInAnyOrder(first, second);
        assertThat(statuses).allSatisfy(status -> {
            assertThat(status.getChannel()).isSameAs(channel);
            assertThat(status.getLastReadAt()).isEqualTo(createdAt);
        });
    }

    @Test
    void createPrivateChannelFailWhenReadStatusSaveFails() {
        // given
        PrivateChannelCreateRequest request = new PrivateChannelCreateRequest(List.of(UUID.randomUUID()));
        User participant = new User("member", "member@example.com", "password", null);
        given(userRepository.findAllById(request.participantIds())).willReturn(List.of(participant));
        DataIntegrityViolationException failure = new DataIntegrityViolationException("읽음 상태 저장 실패");
        given(readStatusRepository.saveAll(anyList())).willThrow(failure);

        // when & then
        assertThatThrownBy(() -> channelService.create(request)).isSameAs(failure);
        then(channelMapper).shouldHaveNoInteractions();
    }

    @Test
    void updateSuccess() {
        // given
        UUID channelId = UUID.randomUUID();
        Channel channel = new Channel(ChannelType.PUBLIC, "공지", "전체 공지사항");
        PublicChannelUpdateRequest request = new PublicChannelUpdateRequest("알림", null);
        ChannelDto expected = new ChannelDto(channelId, ChannelType.PUBLIC,
                request.newName(), channel.getDescription(), List.of(), Instant.MIN);
        given(channelRepository.findById(channelId)).willReturn(Optional.of(channel));
        given(channelMapper.toDto(channel)).willReturn(expected);

        // when
        ChannelDto result = channelService.update(channelId, request);

        // then
        assertThat(channel.getName()).isEqualTo(request.newName());
        assertThat(channel.getDescription()).isEqualTo("전체 공지사항");
        assertThat(result).isEqualTo(expected);
    }

    @Test
    void updateFailWhenChannelIsPrivate() {
        // given
        UUID channelId = UUID.randomUUID();
        Channel channel = new Channel(ChannelType.PRIVATE, null, null);
        PublicChannelUpdateRequest request = new PublicChannelUpdateRequest("알림", "수정한 설명");
        given(channelRepository.findById(channelId)).willReturn(Optional.of(channel));

        // when & then
        assertThatThrownBy(() -> channelService.update(channelId, request))
                .isInstanceOf(PrivateChannelUpdateException.class);
        assertThat(channel.getName()).isNull();
        assertThat(channel.getDescription()).isNull();
    }

    @Test
    void deleteSuccess() {
        // given
        UUID channelId = UUID.randomUUID();
        given(channelRepository.existsById(channelId)).willReturn(true);

        // when
        channelService.delete(channelId);

        // then
        InOrder order = inOrder(messageRepository, readStatusRepository, channelRepository);
        then(messageRepository).should(order).deleteAllByChannelId(channelId);
        then(readStatusRepository).should(order).deleteAllByChannelId(channelId);
        then(channelRepository).should(order).deleteById(channelId);
    }

    @Test
    void deleteFailWhenChannelNotFound() {
        // given
        UUID channelId = UUID.randomUUID();
        given(channelRepository.existsById(channelId)).willReturn(false);

        // when & then
        assertThatThrownBy(() -> channelService.delete(channelId))
                .isInstanceOf(ChannelNotFoundException.class);
        then(messageRepository).shouldHaveNoInteractions();
        then(readStatusRepository).shouldHaveNoInteractions();
        then(channelRepository).should(never()).deleteById(any());
    }

    @Test
    void findAllByUserIdSuccess() {
        // given
        UUID userId = UUID.randomUUID();
        UUID privateChannelId = UUID.randomUUID();
        Channel publicChannel = new Channel(ChannelType.PUBLIC, "공지", "전체 공지사항");
        Channel privateChannel = mock(Channel.class);
        given(privateChannel.getId()).willReturn(privateChannelId);
        User user = new User("member", "member@example.com", "password", null);
        ReadStatus status = new ReadStatus(user, privateChannel, Instant.EPOCH);
        given(readStatusRepository.findAllByUserId(userId)).willReturn(List.of(status));
        given(channelRepository.findAllByTypeOrIdIn(ChannelType.PUBLIC, List.of(privateChannelId)))
                .willReturn(List.of(publicChannel, privateChannel));

        ChannelDto publicDto = new ChannelDto(UUID.randomUUID(), ChannelType.PUBLIC,
                "공지", "전체 공지사항", List.of(), Instant.MIN);
        ChannelDto privateDto = new ChannelDto(privateChannelId, ChannelType.PRIVATE,
                null, null, List.of(), Instant.MIN);
        given(channelMapper.toDto(publicChannel)).willReturn(publicDto);
        given(channelMapper.toDto(privateChannel)).willReturn(privateDto);

        // when
        List<ChannelDto> result = channelService.findAllByUserId(userId);

        // then
        assertThat(result).containsExactlyInAnyOrder(publicDto, privateDto);
    }

    @Test
    void findAllByUserIdFailWhenReadStatusLookupFails() {
        // given
        UUID userId = UUID.randomUUID();
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("읽음 상태 조회 실패");
        given(readStatusRepository.findAllByUserId(userId)).willThrow(failure);

        // when & then
        assertThatThrownBy(() -> channelService.findAllByUserId(userId)).isSameAs(failure);
        then(channelRepository).shouldHaveNoInteractions();
    }
}
