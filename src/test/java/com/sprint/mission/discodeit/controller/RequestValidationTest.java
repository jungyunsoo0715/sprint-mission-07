package com.sprint.mission.discodeit.controller;

import com.sprint.mission.discodeit.dto.data.MessageDto;
import com.sprint.mission.discodeit.dto.data.UserDto;
import com.sprint.mission.discodeit.dto.request.MessageCreateRequest;
import com.sprint.mission.discodeit.dto.request.UserUpdateRequest;
import com.sprint.mission.discodeit.exception.GlobalExceptionHandler;
import com.sprint.mission.discodeit.service.AuthService;
import com.sprint.mission.discodeit.service.ChannelService;
import com.sprint.mission.discodeit.service.MessageService;
import com.sprint.mission.discodeit.service.ReadStatusService;
import com.sprint.mission.discodeit.service.UserService;
import com.sprint.mission.discodeit.service.UserStatusService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RequestValidationTest {

    private static final UUID ID = UUID.randomUUID();
    private static final UUID CHANNEL_ID = UUID.randomUUID();
    private final AuthService auth = mock(AuthService.class);
    private final UserService users = mock(UserService.class);
    private final UserStatusService statuses = mock(UserStatusService.class);
    private final ChannelService channels = mock(ChannelService.class);
    private final ReadStatusService reads = mock(ReadStatusService.class);
    private final MessageService messages = mock(MessageService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new AuthController(auth), new UserController(users, statuses),
            new ChannelController(channels), new ReadStatusController(reads),
            new MessageController(messages))
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();

    @ParameterizedTest
    @CsvSource({
        "POST, /api/auth/login,             {},                   password",
        "POST, /api/channels/public,        '{\"name\":\"  \"}',      name",
        "POST, /api/channels/private,       '{\"participantIds\":[]}', participantIds",
        "POST, /api/readStatuses,           {},                   lastReadAt",
        "PATCH, /api/channels/{id},         '{\"newName\":\" \"}',    newName",
        "PATCH, /api/users/{id}/userStatus, {},                   newLastActiveAt",
        "PATCH, /api/readStatuses/{id},     {},                   newLastReadAt",
        "PATCH, /api/messages/{id},         '{\"newContent\":\" \"}', newContent"
    })
    void rejectsInvalidJsonBeforeCallingServices(String method, String path, String body, String field)
            throws Exception {
        mvc.perform(request(HttpMethod.valueOf(method), path, ID).contentType(APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
            .andExpect(jsonPath("$.exceptionType").value("MethodArgumentNotValidException"))
            .andExpect(jsonPath("$.details." + field + "[0]").isNotEmpty());
        verifyNoInteractions(auth, users, statuses, channels, reads, messages);
    }

    @Test
    void returnsEveryViolationWithoutRejectedValues() throws Exception {
        String body = """
            {"username":"  ", "email":"%s", "password":"%s"}
            """.formatted("invalid".repeat(15), "secret".repeat(11));

        mvc.perform(multipart("/api/users").file(jsonPart("userCreateRequest", body)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.details.username[0]").isNotEmpty())
            .andExpect(jsonPath("$.details.email", hasSize(2)))
            .andExpect(jsonPath("$.details.password[0]").value("비밀번호는 최대 60자까지 입력할 수 있습니다."))
            .andExpect(content().string(not(containsString("secret"))))
            .andExpect(content().string(not(containsString("invalid"))));
        verifyNoInteractions(users);
    }

    @Test
    void acceptsPartialUpdateAtUsernameLimit() throws Exception {
        String name = "a".repeat(50);
        when(users.update(ID, new UserUpdateRequest(name, null, null), Optional.empty()))
            .thenReturn(new UserDto(ID, name, "test@example.org", null, false));

        mvc.perform(multipart(HttpMethod.PATCH, "/api/users/{id}", ID)
                .file(jsonPart("userUpdateRequest", "{\"newUsername\":\"" + name + "\"}")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value(name));
    }

    @Test
    void rejectsBlankAndInvalidFieldsInPartialUpdate() throws Exception {
        String body = """
            {"newUsername":"   ", "newEmail":"", "newPassword":" "}
            """;
        mvc.perform(multipart(HttpMethod.PATCH, "/api/users/{id}", ID).file(jsonPart("userUpdateRequest", body)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.details.newUsername[0]").isNotEmpty())
            .andExpect(jsonPath("$.details.newEmail[0]").isNotEmpty())
            .andExpect(jsonPath("$.details.newPassword[0]").isNotEmpty());
        verifyNoInteractions(users);
    }

    @Test
    void rejectsMissingIdsEvenWithAttachment() throws Exception {
        mvc.perform(multipart("/api/messages")
                .file(jsonPart("messageCreateRequest", "{\"content\":\"\"}"))
                .file("attachments", new byte[]{1}))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.details.channelId[0]").isNotEmpty())
            .andExpect(jsonPath("$.details.authorId[0]").isNotEmpty());
        verifyNoInteractions(messages);
    }

    @Test
    void reportsEmptyMessageAlongsideMissingIds() throws Exception {
        mvc.perform(multipart("/api/messages").file(jsonPart("messageCreateRequest", "{\"content\":\"  \"}")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.exceptionType").value("MethodArgumentNotValidException"))
            .andExpect(jsonPath("$.details.content[0]").isNotEmpty())
            .andExpect(jsonPath("$.details.channelId[0]").isNotEmpty())
            .andExpect(jsonPath("$.details.authorId[0]").isNotEmpty());
        verifyNoInteractions(messages);
    }

    @Test
    void emptyTextRequiresAnAttachment() throws Exception {
        String body = """
            {"content":"", "channelId":"%s", "authorId":"%s"}
            """.formatted(CHANNEL_ID, ID);
        MockMultipartFile part = jsonPart("messageCreateRequest", body);
        mvc.perform(multipart("/api/messages").file(part))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.details.content[0]").isNotEmpty());
        verifyNoInteractions(messages);

        when(messages.create(eq(new MessageCreateRequest("", CHANNEL_ID, ID)), anyList()))
            .thenReturn(new MessageDto(UUID.randomUUID(), null, null, "", CHANNEL_ID, null, List.of()));
        mvc.perform(multipart("/api/messages").file(part).file("attachments", new byte[]{1}))
            .andExpect(status().isCreated());
    }

    @Test
    void rejectsUnreadableBodyWithoutExposingInput() throws Exception {
        mvc.perform(post("/api/readStatuses").contentType(APPLICATION_JSON).content("{\"userId\":\"secret\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
            .andExpect(content().string(not(containsString("secret"))));
        verifyNoInteractions(reads);
    }

    private MockMultipartFile jsonPart(String name, String json) {
        return new MockMultipartFile(name, "", APPLICATION_JSON.toString(), json.getBytes(UTF_8));
    }
}
