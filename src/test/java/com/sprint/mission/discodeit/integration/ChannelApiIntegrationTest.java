package com.sprint.mission.discodeit.integration;

import com.sprint.mission.discodeit.dto.request.PrivateChannelCreateRequest;
import com.sprint.mission.discodeit.dto.request.PublicChannelCreateRequest;
import com.sprint.mission.discodeit.entity.Channel;
import com.sprint.mission.discodeit.entity.ChannelType;
import com.sprint.mission.discodeit.entity.Message;
import com.sprint.mission.discodeit.entity.ReadStatus;
import com.sprint.mission.discodeit.entity.User;
import com.sprint.mission.discodeit.repository.ChannelRepository;
import com.sprint.mission.discodeit.repository.ReadStatusRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChannelApiIntegrationTest extends ApiIntegrationTest {

    @Autowired
    private ChannelRepository channelRepository;
    @Autowired
    private ReadStatusRepository readStatusRepository;

    @Test
    void createPublicChannelSavesChannelWithoutReadStatuses() throws Exception {
        // given
        PublicChannelCreateRequest request = new PublicChannelCreateRequest("공지", "전체 공지사항");

        // when
        ResultActions result = mockMvc.perform(post("/api/channels/public")
                .contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request)));

        // then
        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("PUBLIC"))
                .andExpect(jsonPath("$.name").value(request.name()))
                .andExpect(jsonPath("$.description").value(request.description()))
                .andExpect(jsonPath("$.participants").isArray())
                .andExpect(jsonPath("$.participants").isEmpty());

        Channel saved = findOnlyChannel();
        result.andExpect(jsonPath("$.id").value(saved.getId().toString()));
        assertThat(saved.getType()).isEqualTo(ChannelType.PUBLIC);
        assertThat(saved.getName()).isEqualTo(request.name());
        assertThat(saved.getDescription()).isEqualTo(request.description());
        assertThat(readStatusRepository.count()).isZero();
    }

    @Test
    void createPublicChannelRejectsBlankName() throws Exception {
        // given
        PublicChannelCreateRequest request = new PublicChannelCreateRequest("   ", "전체 공지사항");

        // when
        ResultActions result = mockMvc.perform(post("/api/channels/public")
                .contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request)));

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.details.name[0]").isNotEmpty());

        flushAndClear();
        assertThat(channelRepository.count()).isZero();
    }

    @Test
    void createPrivateChannelInitializesReadStatusesForParticipantsOnly() throws Exception {
        // given
        User alice = saveUser("alice");
        User bob = saveUser("bob");
        saveUser("other");
        flushAndClear();
        PrivateChannelCreateRequest request = new PrivateChannelCreateRequest(List.of(alice.getId(), bob.getId()));

        // when
        ResultActions result = mockMvc.perform(post("/api/channels/private")
                .contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request)));

        // then
        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("PRIVATE"))
                .andExpect(jsonPath("$.participants[*].id", containsInAnyOrder(
                        alice.getId().toString(), bob.getId().toString())));

        Channel saved = findOnlyChannel();
        result.andExpect(jsonPath("$.id").value(saved.getId().toString()));
        assertThat(saved.getType()).isEqualTo(ChannelType.PRIVATE);
        List<ReadStatus> statuses = readStatusRepository.findAll();
        assertThat(statuses).extracting(status -> status.getUser().getId())
                .containsExactlyInAnyOrder(alice.getId(), bob.getId());
        assertThat(statuses).allSatisfy(status -> {
            assertThat(status.getChannel().getId()).isEqualTo(saved.getId());
            assertThat(status.getLastReadAt()).isEqualTo(saved.getCreatedAt());
        });
    }

    @Test
    void createPrivateChannelRejectsEmptyParticipants() throws Exception {
        // given
        PrivateChannelCreateRequest request = new PrivateChannelCreateRequest(List.of());

        // when
        ResultActions result = mockMvc.perform(post("/api/channels/private")
                .contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(request)));

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.details.participantIds[0]").isNotEmpty());

        flushAndClear();
        assertThat(channelRepository.count()).isZero();
        assertThat(readStatusRepository.count()).isZero();
    }

    @Test
    void updatePublicChannelKeepsOmittedDescription() throws Exception {
        // given
        Channel channel = savePublicChannel("공지");
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(patch("/api/channels/{channelId}", channel.getId())
                .contentType(APPLICATION_JSON)
                .content("""
                        {"newName":"알림"}
                        """));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(channel.getId().toString()))
                .andExpect(jsonPath("$.name").value("알림"))
                .andExpect(jsonPath("$.description").value(channel.getDescription()));

        flushAndClear();
        Channel updated = channelRepository.findById(channel.getId()).orElseThrow();
        assertThat(updated.getName()).isEqualTo("알림");
        assertThat(updated.getDescription()).isEqualTo(channel.getDescription());
    }

    @Test
    void updatePrivateChannelIsRejectedWithoutChanges() throws Exception {
        // given
        Channel channel = new Channel(ChannelType.PRIVATE, null, null);
        entityManager.persist(channel);
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(patch("/api/channels/{channelId}", channel.getId())
                .contentType(APPLICATION_JSON)
                .content("""
                        {"newName":"알림", "newDescription":"변경된 설명"}
                        """));

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("PRIVATE_CHANNEL_UPDATE"))
                .andExpect(jsonPath("$.details.channelId").value(channel.getId().toString()));

        flushAndClear();
        Channel unchanged = channelRepository.findById(channel.getId()).orElseThrow();
        assertThat(unchanged.getType()).isEqualTo(ChannelType.PRIVATE);
        assertThat(unchanged.getName()).isNull();
        assertThat(unchanged.getDescription()).isNull();
    }

    @Test
    void deleteChannelRemovesItsMessagesAndReadStatusesOnly() throws Exception {
        // given
        User author = saveUser("alice");
        Channel channel = savePublicChannel("공지");
        Channel other = savePublicChannel("자유");
        Message message = saveMessage(channel, author, "공지사항");
        Message otherMessage = saveMessage(other, author, "다른 채널의 메시지");
        ReadStatus readStatus = new ReadStatus(author, channel, channel.getCreatedAt());
        ReadStatus otherStatus = new ReadStatus(author, other, other.getCreatedAt());
        entityManager.persist(readStatus);
        entityManager.persist(otherStatus);
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(delete("/api/channels/{channelId}", channel.getId()));

        // then
        result.andExpect(status().isNoContent())
                .andExpect(content().string(""));
        flushAndClear();
        assertThat(channelRepository.existsById(channel.getId())).isFalse();
        assertThat(entityManager.find(Message.class, message.getId())).isNull();
        assertThat(readStatusRepository.existsById(readStatus.getId())).isFalse();
        assertThat(channelRepository.existsById(other.getId())).isTrue();
        assertThat(entityManager.find(Message.class, otherMessage.getId())).isNotNull();
        assertThat(readStatusRepository.existsById(otherStatus.getId())).isTrue();
    }

    @Test
    void deleteMissingChannelReturnsNotFoundAndKeepsExistingChannel() throws Exception {
        // given
        Channel existing = savePublicChannel("공지");
        UUID missingId = UUID.randomUUID();
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(delete("/api/channels/{channelId}", missingId));

        // then
        result.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("CHANNEL_NOT_FOUND"))
                .andExpect(jsonPath("$.details.channelId").value(missingId.toString()));
        flushAndClear();
        assertThat(channelRepository.existsById(existing.getId())).isTrue();
    }

    private Channel findOnlyChannel() {
        flushAndClear();
        List<Channel> channels = channelRepository.findAll();
        assertThat(channels).hasSize(1);
        return channels.get(0);
    }
}
