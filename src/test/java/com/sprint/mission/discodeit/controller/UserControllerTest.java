package com.sprint.mission.discodeit.controller;

import com.sprint.mission.discodeit.dto.data.BinaryContentDto;
import com.sprint.mission.discodeit.dto.data.UserDto;
import com.sprint.mission.discodeit.dto.request.BinaryContentCreateRequest;
import com.sprint.mission.discodeit.dto.request.UserCreateRequest;
import com.sprint.mission.discodeit.exception.user.UserAlreadyExistsException;
import com.sprint.mission.discodeit.service.UserService;
import com.sprint.mission.discodeit.service.UserStatusService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@WebMvcTest(UserController.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private UserService userService;
    @MockitoBean
    private UserStatusService userStatusService;

    @Test
    void createSuccessWithProfile() throws Exception {
        // given
        UserCreateRequest request = new UserCreateRequest("member", "member@example.com", "Password123!");
        byte[] bytes = {1, 2, 3};
        MockMultipartFile profile = new MockMultipartFile("profile", "profile.png", "image/png", bytes);
        BinaryContentDto profileDto = new BinaryContentDto(UUID.randomUUID(), "profile.png", 3L, "image/png");
        UserDto user = new UserDto(UUID.randomUUID(), request.username(), request.email(), profileDto, true);
        given(userService.create(eq(request), any())).willReturn(user);

        // when & then
        mockMvc.perform(multipart("/api/users").file(userCreatePart(request)).file(profile))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(user.id().toString()))
                .andExpect(jsonPath("$.username").value(request.username()))
                .andExpect(jsonPath("$.email").value(request.email()))
                .andExpect(jsonPath("$.profile.id").value(profileDto.id().toString()))
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath());

        ArgumentCaptor<Optional<BinaryContentCreateRequest>> profileCaptor = ArgumentCaptor.captor();
        then(userService).should().create(eq(request), profileCaptor.capture());
        BinaryContentCreateRequest capturedProfile = profileCaptor.getValue().orElseThrow();
        assertThat(capturedProfile.fileName()).isEqualTo("profile.png");
        assertThat(capturedProfile.contentType()).isEqualTo("image/png");
        assertThat(capturedProfile.bytes()).containsExactly(bytes);
    }

    @Test
    void createFailWhenEmailAlreadyExists() throws Exception {
        // given
        UserCreateRequest request = new UserCreateRequest("member", "member@example.com", "Password123!");
        given(userService.create(request, Optional.empty())).willThrow(new UserAlreadyExistsException("email"));

        // when & then
        mockMvc.perform(multipart("/api/users").file(userCreatePart(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("DUPLICATE_USER"))
                .andExpect(jsonPath("$.details.field").value("email"))
                .andExpect(jsonPath("$.exceptionType").value("UserAlreadyExistsException"));
        then(userService).should().create(request, Optional.empty());
    }

    private MockMultipartFile userCreatePart(UserCreateRequest request) {
        return new MockMultipartFile("userCreateRequest", "", APPLICATION_JSON_VALUE,
                objectMapper.writeValueAsBytes(request));
    }
}
