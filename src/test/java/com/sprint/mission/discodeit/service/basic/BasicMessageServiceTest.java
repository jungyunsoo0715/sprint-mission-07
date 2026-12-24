package com.sprint.mission.discodeit.service.basic;

import com.sprint.mission.discodeit.dto.data.MessageDto;
import com.sprint.mission.discodeit.dto.request.BinaryContentCreateRequest;
import com.sprint.mission.discodeit.dto.request.MessageCreateRequest;
import com.sprint.mission.discodeit.dto.request.MessageUpdateRequest;
import com.sprint.mission.discodeit.dto.response.PageResponse;
import com.sprint.mission.discodeit.entity.Channel;
import com.sprint.mission.discodeit.entity.ChannelType;
import com.sprint.mission.discodeit.entity.Message;
import com.sprint.mission.discodeit.entity.User;
import com.sprint.mission.discodeit.exception.message.MessageNotFoundException;
import com.sprint.mission.discodeit.exception.user.UserNotFoundException;
import com.sprint.mission.discodeit.mapper.MessageMapper;
import com.sprint.mission.discodeit.mapper.PageResponseMapper;
import com.sprint.mission.discodeit.repository.BinaryContentRepository;
import com.sprint.mission.discodeit.repository.ChannelRepository;
import com.sprint.mission.discodeit.repository.MessageRepository;
import com.sprint.mission.discodeit.repository.UserRepository;
import com.sprint.mission.discodeit.storage.BinaryContentStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class BasicMessageServiceTest {

    @Mock
    private MessageRepository messageRepository;
    @Mock
    private ChannelRepository channelRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private MessageMapper messageMapper;
    @Mock
    private BinaryContentStorage binaryContentStorage;
    @Mock
    private BinaryContentRepository binaryContentRepository;
    // 페이지 응답 변환은 외부 의존성이 없는 인터페이스의 기본 메서드를 그대로 사용한다.
    @Mock(answer = Answers.CALLS_REAL_METHODS)
    private PageResponseMapper pageResponseMapper;
    @InjectMocks
    private BasicMessageService messageService;

    @Captor
    private ArgumentCaptor<Message> messageCaptor;

    @Test
    void createSuccess() {
        // given
        UUID channelId = UUID.randomUUID();
        UUID authorId = UUID.randomUUID();
        Channel channel = new Channel(ChannelType.PUBLIC, "공지", "전체 공지사항");
        User author = new User("author", "author@example.com", "password", null);
        MessageCreateRequest request = new MessageCreateRequest("첫 번째 공지", channelId, authorId);
        MessageDto expected = mock(MessageDto.class);
        given(channelRepository.findById(channelId)).willReturn(Optional.of(channel));
        given(userRepository.findById(authorId)).willReturn(Optional.of(author));
        given(messageMapper.toDto(any(Message.class))).willReturn(expected);

        // when
        MessageDto result = messageService.create(request, List.of());

        // then
        then(messageRepository).should().save(messageCaptor.capture());
        Message message = messageCaptor.getValue();
        assertThat(message.getContent()).isEqualTo(request.content());
        assertThat(message.getChannel()).isSameAs(channel);
        assertThat(message.getAuthor()).isSameAs(author);
        assertThat(message.getAttachments()).isEmpty();
        then(messageMapper).should().toDto(message);
        assertThat(result).isSameAs(expected);
    }

    @Test
    void createFailWhenAuthorNotFound() {
        // given
        UUID channelId = UUID.randomUUID();
        UUID authorId = UUID.randomUUID();
        Channel channel = new Channel(ChannelType.PUBLIC, "공지", "전체 공지사항");
        MessageCreateRequest request = new MessageCreateRequest("첨부 공지", channelId, authorId);
        BinaryContentCreateRequest attachment = new BinaryContentCreateRequest(
                "notice.txt", "text/plain", new byte[]{1});
        given(channelRepository.findById(channelId)).willReturn(Optional.of(channel));
        given(userRepository.findById(authorId)).willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> messageService.create(request, List.of(attachment)))
                .isInstanceOf(UserNotFoundException.class);
        then(binaryContentRepository).shouldHaveNoInteractions();
        then(binaryContentStorage).shouldHaveNoInteractions();
        then(messageRepository).should(never()).save(any());
    }

    @Test
    void updateSuccess() {
        // given
        UUID messageId = UUID.randomUUID();
        Channel channel = new Channel(ChannelType.PUBLIC, "공지", "전체 공지사항");
        User author = new User("author", "author@example.com", "password", null);
        Message message = new Message("이전 내용", channel, author, List.of());
        MessageUpdateRequest request = new MessageUpdateRequest("수정한 내용");
        MessageDto expected = mock(MessageDto.class);
        given(messageRepository.findById(messageId)).willReturn(Optional.of(message));
        given(messageMapper.toDto(message)).willReturn(expected);

        // when
        MessageDto result = messageService.update(messageId, request);

        // then
        assertThat(message.getContent()).isEqualTo(request.newContent());
        assertThat(message.getChannel()).isSameAs(channel);
        assertThat(message.getAuthor()).isSameAs(author);
        assertThat(result).isSameAs(expected);
    }

    @Test
    void updateFailWhenMessageNotFound() {
        // given
        UUID messageId = UUID.randomUUID();
        MessageUpdateRequest request = new MessageUpdateRequest("수정한 내용");
        given(messageRepository.findById(messageId)).willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> messageService.update(messageId, request))
                .isInstanceOf(MessageNotFoundException.class);
        then(messageMapper).shouldHaveNoInteractions();
    }

    @Test
    void deleteSuccess() {
        // given
        UUID messageId = UUID.randomUUID();
        given(messageRepository.existsById(messageId)).willReturn(true);

        // when
        messageService.delete(messageId);

        // then
        then(messageRepository).should().deleteById(messageId);
    }

    @Test
    void deleteFailWhenMessageNotFound() {
        // given
        UUID messageId = UUID.randomUUID();
        given(messageRepository.existsById(messageId)).willReturn(false);

        // when & then
        assertThatThrownBy(() -> messageService.delete(messageId))
                .isInstanceOf(MessageNotFoundException.class);
        then(messageRepository).should(never()).deleteById(any());
    }

    @Test
    void findAllByChannelIdSuccess() {
        // given
        UUID channelId = UUID.randomUUID();
        Instant cursor = Instant.parse("2026-12-22T00:00:00Z");
        Pageable pageable = PageRequest.of(0, 10);
        Message message1 = mock(Message.class);
        Message message2 = mock(Message.class);
        Slice<Message> messages = new SliceImpl<>(List.of(message1, message2), pageable, false);
        given(messageRepository.findAllByChannelIdWithAuthor(channelId, cursor, pageable)).willReturn(messages);

        MessageDto newer = new MessageDto(UUID.randomUUID(), cursor.minusSeconds(10), null,
                "최근 메시지", channelId, null, List.of());
        MessageDto older = new MessageDto(UUID.randomUUID(), cursor.minusSeconds(20), null,
                "이전 메시지", channelId, null, List.of());
        given(messageMapper.toDto(message1)).willReturn(newer);
        given(messageMapper.toDto(message2)).willReturn(older);

        // when
        PageResponse<MessageDto> result = messageService.findAllByChannelId(channelId, cursor, pageable);

        // then
        assertThat(result.content()).containsExactly(newer, older);
        assertThat(result.nextCursor()).isEqualTo(older.createdAt());
        assertThat(result.size()).isEqualTo(pageable.getPageSize());
        assertThat(result.hasNext()).isFalse();
    }

    @Test
    void findAllByChannelIdFailWhenMessageLookupFails() {
        // given
        UUID channelId = UUID.randomUUID();
        Instant cursor = Instant.parse("2026-12-22T00:00:00Z");
        PageRequest pageable = PageRequest.of(0, 10);
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("메시지 조회 실패");
        given(messageRepository.findAllByChannelIdWithAuthor(channelId, cursor, pageable)).willThrow(failure);

        // when & then
        assertThatThrownBy(() -> messageService.findAllByChannelId(channelId, cursor, pageable))
                .isSameAs(failure);
        then(pageResponseMapper).shouldHaveNoInteractions();
    }
}
