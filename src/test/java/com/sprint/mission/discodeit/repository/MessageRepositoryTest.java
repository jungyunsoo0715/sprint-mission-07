package com.sprint.mission.discodeit.repository;

import com.sprint.mission.discodeit.entity.Channel;
import com.sprint.mission.discodeit.entity.ChannelType;
import com.sprint.mission.discodeit.entity.Message;
import com.sprint.mission.discodeit.entity.User;
import com.sprint.mission.discodeit.entity.UserStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@EnableJpaAuditing
class MessageRepositoryTest {

    private static final Instant CURSOR = Instant.parse("2026-12-22T00:00:00Z");
    private static final PageRequest PAGE = PageRequest.of(0, 2, Sort.Direction.DESC, "createdAt");

    @Autowired
    private MessageRepository messageRepository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final Channel channel = new Channel(ChannelType.PUBLIC, "공지", null);
    private final Channel otherChannel = new Channel(ChannelType.PUBLIC, "자유", null);
    private final User author = new User("alice", "alice@example.com", "password", null);

    @BeforeEach
    void setUp() {
        new UserStatus(author, CURSOR);
        entityManager.persist(author);
        entityManager.persist(channel);
        entityManager.persist(otherChannel);
    }

    @Test
    void findAllByChannelIdWithAuthorReturnsNewestMessagesFirst() {
        // given
        saveMessageAt(channel, "첫 번째", CURSOR.minusSeconds(30));
        saveMessageAt(channel, "세 번째", CURSOR.minusSeconds(10));
        saveMessageAt(channel, "두 번째", CURSOR.minusSeconds(20));
        entityManager.clear();

        // when
        Slice<Message> result = messageRepository.findAllByChannelIdWithAuthor(
            channel.getId(), CURSOR, PAGE);
        entityManager.clear();

        // then
        assertThat(result.getContent()).extracting(Message::getContent)
            .containsExactly("세 번째", "두 번째");
        assertThat(result.getSize()).isEqualTo(2);
        assertThat(result.hasNext()).isTrue();
        // 영속성 컨텍스트를 비운 뒤에도 작성자와 접속 상태를 추가 조회 없이 읽을 수 있다.
        User loadedAuthor = result.getContent().get(0).getAuthor();
        assertThat(loadedAuthor.getUsername()).isEqualTo(author.getUsername());
        assertThat(loadedAuthor.getStatus().getLastActiveAt()).isEqualTo(CURSOR);

        // 첫 페이지의 마지막 메시지 시각으로 이어서 조회하면 남은 한 건만 반환된다.
        Instant nextCursor = result.getContent().get(1).getCreatedAt();
        Slice<Message> next = messageRepository.findAllByChannelIdWithAuthor(
            channel.getId(), nextCursor, PAGE);
        assertThat(next.getContent()).extracting(Message::getContent).containsExactly("첫 번째");
        assertThat(next.hasNext()).isFalse();
    }

    @Test
    void findAllByChannelIdWithAuthorExcludesOtherChannelsAndMessagesAtOrAfterCursor() {
        // given
        saveMessageAt(otherChannel, "다른 채널", CURSOR.minusSeconds(10));
        saveMessageAt(channel, "커서와 같은 시각", CURSOR);
        saveMessageAt(channel, "커서 이후", CURSOR.plusSeconds(10));
        entityManager.clear();

        // when
        Slice<Message> result = messageRepository.findAllByChannelIdWithAuthor(
            channel.getId(), CURSOR, PAGE);

        // then
        assertThat(result.getContent()).isEmpty();
        assertThat(result.hasNext()).isFalse();
    }

    @Test
    void findLastMessageAtByChannelIdReturnsLatestTimeInChannel() {
        // given
        saveMessageAt(channel, "최근 메시지", CURSOR);
        saveMessageAt(channel, "이전 메시지", CURSOR.minusSeconds(10));
        saveMessageAt(otherChannel, "다른 채널", CURSOR.plusSeconds(10));
        entityManager.clear();

        // when
        Optional<Instant> result = messageRepository.findLastMessageAtByChannelId(channel.getId());

        // then
        assertThat(result).contains(CURSOR);
    }

    @Test
    void findLastMessageAtByChannelIdReturnsEmptyWhenChannelHasNoMessages() {
        // given
        saveMessage(otherChannel, "다른 채널");
        entityManager.clear();

        // when
        Optional<Instant> result = messageRepository.findLastMessageAtByChannelId(channel.getId());

        // then
        assertThat(result).isEmpty();
    }

    @Test
    void deleteAllByChannelIdDeletesOnlyMessagesInTargetChannel() {
        // given
        saveMessage(channel, "첫 번째");
        saveMessage(channel, "두 번째");
        Message remaining = saveMessage(otherChannel, "다른 채널");
        entityManager.clear();

        // when
        messageRepository.deleteAllByChannelId(channel.getId());
        entityManager.flush();
        entityManager.clear();

        // then
        assertThat(messageRepository.findAll()).extracting(Message::getId)
            .containsExactly(remaining.getId());
    }

    @Test
    void deleteAllByChannelIdKeepsMessagesWhenTargetChannelIsEmpty() {
        // given
        Message remaining = saveMessage(otherChannel, "다른 채널");
        entityManager.clear();

        // when
        messageRepository.deleteAllByChannelId(channel.getId());
        entityManager.flush();
        entityManager.clear();

        // then
        assertThat(messageRepository.findAll()).extracting(Message::getId)
            .containsExactly(remaining.getId());
    }

    private Message saveMessage(Channel target, String content) {
        return messageRepository.saveAndFlush(new Message(content, target, author, List.of()));
    }

    private void saveMessageAt(Channel target, String content, Instant createdAt) {
        Message message = saveMessage(target, content);
        // JPA가 자동으로 채운 생성 시각을 고정해 커서 경계와 정렬 순서를 재현한다.
        jdbcTemplate.update("UPDATE messages SET created_at = ? WHERE id = ?",
            createdAt.atOffset(ZoneOffset.UTC), message.getId());
    }
}
