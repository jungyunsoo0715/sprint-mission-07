package com.sprint.mission.discodeit.integration;

import com.sprint.mission.discodeit.dto.data.UserDto;
import com.sprint.mission.discodeit.dto.request.UserCreateRequest;
import com.sprint.mission.discodeit.entity.User;
import com.sprint.mission.discodeit.entity.UserStatus;
import com.sprint.mission.discodeit.repository.UserRepository;
import com.sprint.mission.discodeit.repository.UserStatusRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserApiIntegrationTest extends ApiIntegrationTest {

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private UserStatusRepository userStatusRepository;

    @Test
    void createStoresUserAndInitialStatus() throws Exception {
        // given
        UserCreateRequest request = new UserCreateRequest("alice", "alice@example.com", "password");

        // when
        ResultActions result = mockMvc.perform(multipart("/api/users")
                .file(jsonPart("userCreateRequest", request)));

        // then
        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(request.username()))
                .andExpect(jsonPath("$.email").value(request.email()))
                .andExpect(jsonPath("$.online").value(true))
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath());

        flushAndClear();
        User saved = userRepository.findByUsername(request.username()).orElseThrow();
        result.andExpect(jsonPath("$.id").value(saved.getId().toString()));
        assertThat(saved.getEmail()).isEqualTo(request.email());
        assertThat(saved.getProfile()).isNull();
        UserStatus status = userStatusRepository.findByUserId(saved.getId()).orElseThrow();
        assertThat(status.getLastActiveAt()).isNotNull();
        assertThat(status.isOnline()).isTrue();
    }

    @Test
    void createRejectsDuplicateEmail() throws Exception {
        // given
        User existing = saveUser("alice");
        flushAndClear();
        UserCreateRequest request = new UserCreateRequest("bob", existing.getEmail(), "another-password");

        // when
        ResultActions result = mockMvc.perform(multipart("/api/users")
                .file(jsonPart("userCreateRequest", request)));

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("DUPLICATE_USER"))
                .andExpect(jsonPath("$.details.field").value("email"));
        assertOnlyUserUnchanged(existing);
    }

    @Test
    void updateChangesOnlySuppliedFields() throws Exception {
        // given
        User user = saveUser("alice");
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(multipart(HttpMethod.PATCH, "/api/users/{userId}", user.getId())
                .file(jsonPart("userUpdateRequest", Map.of("newUsername", "renamed"))));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId().toString()))
                .andExpect(jsonPath("$.username").value("renamed"))
                .andExpect(jsonPath("$.email").value(user.getEmail()))
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath());

        flushAndClear();
        User updated = userRepository.findById(user.getId()).orElseThrow();
        assertThat(updated.getUsername()).isEqualTo("renamed");
        assertThat(updated.getEmail()).isEqualTo(user.getEmail());
        assertThat(updated.getPassword()).isEqualTo(user.getPassword());
        assertThat(updated.getStatus().getId()).isEqualTo(user.getStatus().getId());
    }

    @Test
    void updateReturnsNotFoundForUnknownUser() throws Exception {
        // given
        User existing = saveUser("alice");
        UUID missingId = UUID.randomUUID();
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(multipart(HttpMethod.PATCH, "/api/users/{userId}", missingId)
                .file(jsonPart("userUpdateRequest", Map.of("newUsername", "renamed"))));

        // then
        result.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"))
                .andExpect(jsonPath("$.details.userId").value(missingId.toString()));
        assertOnlyUserUnchanged(existing);
    }

    @Test
    void deleteRemovesUserAndStatus() throws Exception {
        // given
        User user = saveUser("alice");
        flushAndClear();
        UUID statusId = user.getStatus().getId();
        assertThat(userStatusRepository.existsById(statusId)).isTrue();

        // when
        ResultActions result = mockMvc.perform(delete("/api/users/{userId}", user.getId()));

        // then
        result.andExpect(status().isNoContent())
                .andExpect(content().string(""));
        flushAndClear();
        assertThat(userRepository.existsById(user.getId())).isFalse();
        assertThat(userStatusRepository.existsById(statusId)).isFalse();
    }

    @Test
    void deleteReturnsNotFoundForUnknownUser() throws Exception {
        // given
        User existing = saveUser("alice");
        UUID missingId = UUID.randomUUID();
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(delete("/api/users/{userId}", missingId));

        // then
        result.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"))
                .andExpect(jsonPath("$.details.userId").value(missingId.toString()));
        assertOnlyUserUnchanged(existing);
    }

    @Test
    void findAllReturnsEachUsersOnlineStatus() throws Exception {
        // given
        User online = saveUser("alice");
        User offline = saveUser("bob");
        offline.getStatus().update(Instant.EPOCH);
        flushAndClear();

        // when
        ResultActions result = mockMvc.perform(get("/api/users"));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$[*].password").doesNotHaveJsonPath());
        byte[] body = result.andReturn().getResponse().getContentAsByteArray();
        UserDto[] users = objectMapper.readValue(body, UserDto[].class);
        assertThat(users).containsExactlyInAnyOrder(
                new UserDto(online.getId(), online.getUsername(), online.getEmail(), null, true),
                new UserDto(offline.getId(), offline.getUsername(), offline.getEmail(), null, false));
    }

    @Test
    void findAllReturnsEmptyArrayWhenNoUsersExist() throws Exception {
        // given
        assertThat(userRepository.count()).isZero();

        // when
        ResultActions result = mockMvc.perform(get("/api/users"));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    private void assertOnlyUserUnchanged(User existing) {
        flushAndClear();
        assertThat(userRepository.count()).isEqualTo(1);
        assertThat(userStatusRepository.count()).isEqualTo(1);
        User saved = userRepository.findById(existing.getId()).orElseThrow();
        assertThat(saved.getUsername()).isEqualTo(existing.getUsername());
        assertThat(saved.getEmail()).isEqualTo(existing.getEmail());
        assertThat(saved.getPassword()).isEqualTo(existing.getPassword());
        assertThat(saved.getStatus().getId()).isEqualTo(existing.getStatus().getId());
    }
}
