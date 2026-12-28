package com.sprint.mission.discodeit.integration;

import com.sprint.mission.discodeit.dto.data.MessageDto;
import com.sprint.mission.discodeit.dto.request.MessageCreateRequest;
import com.sprint.mission.discodeit.dto.request.MessageUpdateRequest;
import com.sprint.mission.discodeit.entity.Channel;
import com.sprint.mission.discodeit.entity.Message;
import com.sprint.mission.discodeit.entity.User;
import com.sprint.mission.discodeit.repository.MessageRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MessageApiIntegrationTest extends ApiIntegrationTest {

    @Autowired
    private MessageRepository messageRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void createSavesMessageWithChannelAndAuthor() throws Exception {
        // given
        Channel channel = savePublicChannel("공지");
        User author = saveUser("alice");
        MessageCreateRequest request = new MessageCreateRequest("첫 공지", channel.getId(), author.getId());
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(multipart("/api/messages")
                .file(jsonPart("messageCreateRequest", request)));

        // then
        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.content").value(request.content()))
                .andExpect(jsonPath("$.channelId").value(channel.getId().toString()))
                .andExpect(jsonPath("$.author.id").value(author.getId().toString()))
                .andExpect(jsonPath("$.author.username").value(author.getUsername()))
                .andExpect(jsonPath("$.attachments").isArray())
                .andExpect(jsonPath("$.attachments").isEmpty());

        flushAndClear();
        byte[] body = result.andReturn().getResponse().getContentAsByteArray();
        MessageDto response = objectMapper.readValue(body, MessageDto.class);
        Message saved = messageRepository.findById(response.id()).orElseThrow();
        assertThat(saved.getContent()).isEqualTo(request.content());
        assertThat(saved.getChannel().getId()).isEqualTo(channel.getId());
        assertThat(saved.getAuthor().getId()).isEqualTo(author.getId());
    }

    @Test
    void createFailsWithoutSavingWhenAuthorNotFound() throws Exception {
        // given
        Channel channel = savePublicChannel("공지");
        UUID missingAuthorId = UUID.randomUUID();
        MessageCreateRequest request = new MessageCreateRequest("첫 공지", channel.getId(), missingAuthorId);
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(multipart("/api/messages")
                .file(jsonPart("messageCreateRequest", request)));

        // then
        result.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"))
                .andExpect(jsonPath("$.details.userId").value(missingAuthorId.toString()))
                .andExpect(jsonPath("$.exceptionType").value("UserNotFoundException"));

        flushAndClear();
        assertThat(messageRepository.count()).isZero();
    }

    @Test
    void updateChangesContentAndKeepsChannelAndAuthor() throws Exception {
        // given
        Channel channel = savePublicChannel("공지");
        User author = saveUser("alice");
        Message message = saveMessage(channel, author, "수정 전");
        MessageUpdateRequest request = new MessageUpdateRequest("수정 후");
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(patch("/api/messages/{messageId}", message.getId())
                .contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request)));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(message.getId().toString()))
                .andExpect(jsonPath("$.content").value(request.newContent()))
                .andExpect(jsonPath("$.channelId").value(channel.getId().toString()))
                .andExpect(jsonPath("$.author.id").value(author.getId().toString()));

        flushAndClear();
        Message updated = messageRepository.findById(message.getId()).orElseThrow();
        assertThat(updated.getContent()).isEqualTo(request.newContent());
        assertThat(updated.getChannel().getId()).isEqualTo(channel.getId());
        assertThat(updated.getAuthor().getId()).isEqualTo(author.getId());
    }

    @Test
    void updateFailsWhenMessageNotFound() throws Exception {
        // given
        Message existing = saveMessage(savePublicChannel("공지"), saveUser("alice"), "기존 공지");
        UUID missingId = UUID.randomUUID();
        MessageUpdateRequest request = new MessageUpdateRequest("수정 요청");
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(patch("/api/messages/{messageId}", missingId)
                .contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request)));

        // then
        result.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("MESSAGE_NOT_FOUND"))
                .andExpect(jsonPath("$.details.messageId").value(missingId.toString()))
                .andExpect(jsonPath("$.exceptionType").value("MessageNotFoundException"));

        flushAndClear();
        assertThat(messageRepository.count()).isEqualTo(1);
        Message unchanged = messageRepository.findById(existing.getId()).orElseThrow();
        assertThat(unchanged.getContent()).isEqualTo(existing.getContent());
    }

    @Test
    void deleteRemovesOnlyRequestedMessage() throws Exception {
        // given
        Channel channel = savePublicChannel("공지");
        User author = saveUser("alice");
        Message target = saveMessage(channel, author, "삭제할 공지");
        Message remaining = saveMessage(channel, author, "유지할 공지");
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(delete("/api/messages/{messageId}", target.getId()));

        // then
        result.andExpect(status().isNoContent())
                .andExpect(content().string(""));

        flushAndClear();
        assertThat(messageRepository.findAll()).extracting(Message::getId)
                .containsExactly(remaining.getId());
    }

    @Test
    void deleteFailsWhenMessageNotFound() throws Exception {
        // given
        Message existing = saveMessage(savePublicChannel("공지"), saveUser("alice"), "기존 공지");
        UUID missingId = UUID.randomUUID();
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(delete("/api/messages/{messageId}", missingId));

        // then
        result.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("MESSAGE_NOT_FOUND"))
                .andExpect(jsonPath("$.details.messageId").value(missingId.toString()))
                .andExpect(jsonPath("$.exceptionType").value("MessageNotFoundException"));

        flushAndClear();
        assertThat(messageRepository.findAll()).extracting(Message::getId)
                .containsExactly(existing.getId());
    }

    @Test
    void findAllByChannelIdUsesNextCursorWithoutRepeatingMessages() throws Exception {
        // given
        Channel channel = savePublicChannel("공지");
        Channel otherChannel = savePublicChannel("자유");
        User author = saveUser("alice");
        Instant oldest = Instant.parse("2024-01-01T00:00:00Z");
        saveMessageAt(channel, author, "첫 번째", oldest);
        saveMessageAt(channel, author, "세 번째", oldest.plusSeconds(20));
        saveMessageAt(otherChannel, author, "다른 채널", oldest.plusSeconds(15));
        saveMessageAt(channel, author, "두 번째", oldest.plusSeconds(10));
        flushAndClear();

        // when
        ResultActions first = mockMvc.perform(get("/api/messages")
                .param("channelId", channel.getId().toString())
                .param("size", "2"));

        // then
        first.andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].content").value("세 번째"))
                .andExpect(jsonPath("$.content[0].author.id").value(author.getId().toString()))
                .andExpect(jsonPath("$.content[1].content").value("두 번째"))
                .andExpect(jsonPath("$.nextCursor").value(oldest.plusSeconds(10).toString()))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.hasNext").value(true));

        // 첫 응답에서 받은 커서를 그대로 다음 요청에 사용한다.
        byte[] body = first.andReturn().getResponse().getContentAsByteArray();
        String cursor = objectMapper.readTree(body).get("nextCursor").asString();
        flushAndClear();
        mockMvc.perform(get("/api/messages")
                .param("channelId", channel.getId().toString())
                .param("cursor", cursor)
                .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].content").value("첫 번째"))
                .andExpect(jsonPath("$.nextCursor").value(oldest.toString()))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void findAllByChannelIdReturnsEmptyPageWhenChannelHasNoMessages() throws Exception {
        // given
        Channel channel = savePublicChannel("공지");
        saveMessage(savePublicChannel("자유"), saveUser("alice"), "다른 채널");
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(get("/api/messages")
                .param("channelId", channel.getId().toString()));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.nextCursor").hasJsonPath())
                .andExpect(jsonPath("$.nextCursor").value(nullValue()))
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    private void saveMessageAt(Channel channel, User author, String content, Instant createdAt) {
        Message message = saveMessage(channel, author, content);
        entityManager.flush();
        // 생성 시각을 고정해 테스트 실행 속도와 상관없이 페이지 순서를 재현한다.
        jdbcTemplate.update("UPDATE messages SET created_at = ? WHERE id = ?",
                createdAt.atOffset(ZoneOffset.UTC), message.getId());
    }
}
