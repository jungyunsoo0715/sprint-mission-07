package com.sprint.mission.discodeit.controller;

import com.sprint.mission.discodeit.dto.data.ChannelDto;
import com.sprint.mission.discodeit.dto.request.PublicChannelUpdateRequest;
import com.sprint.mission.discodeit.entity.ChannelType;
import com.sprint.mission.discodeit.exception.channel.PrivateChannelUpdateException;
import com.sprint.mission.discodeit.service.ChannelService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@WebMvcTest(ChannelController.class)
class ChannelControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private ChannelService channelService;

    @Test
    void updateSuccess() throws Exception {
        // given
        UUID channelId = UUID.randomUUID();
        PublicChannelUpdateRequest request = new PublicChannelUpdateRequest("알림", null);
        ChannelDto channel = new ChannelDto(channelId, ChannelType.PUBLIC,
                request.newName(), "전체 공지사항", List.of(), null);
        given(channelService.update(channelId, request)).willReturn(channel);

        // when & then
        mockMvc.perform(patch("/api/channels/{channelId}", channelId)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"newName":"알림"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(channelId.toString()))
                .andExpect(jsonPath("$.type").value("PUBLIC"))
                .andExpect(jsonPath("$.name").value(request.newName()))
                .andExpect(jsonPath("$.description").value(channel.description()));
        then(channelService).should().update(channelId, request);
    }

    @Test
    void updateFailWhenChannelIsPrivate() throws Exception {
        // given
        UUID channelId = UUID.randomUUID();
        PublicChannelUpdateRequest request = new PublicChannelUpdateRequest("알림", null);
        given(channelService.update(channelId, request)).willThrow(new PrivateChannelUpdateException(channelId));

        // when & then
        mockMvc.perform(patch("/api/channels/{channelId}", channelId)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"newName":"알림"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("PRIVATE_CHANNEL_UPDATE"))
                .andExpect(jsonPath("$.details.channelId").value(channelId.toString()))
                .andExpect(jsonPath("$.exceptionType").value("PrivateChannelUpdateException"));
        then(channelService).should().update(channelId, request);
    }
}
