package com.sprint.mission.discodeit.exception;

import com.sprint.mission.discodeit.exception.channel.PrivateChannelUpdateException;
import com.sprint.mission.discodeit.exception.storage.StorageIOException;
import com.sprint.mission.discodeit.exception.user.UserNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.NoSuchElementException;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionHandlerTest {

    private static final UUID ID = UUID.randomUUID();
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new TestController())
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();

    @Test
    void returnsUserDetails() throws Exception {
        mvc.perform(get("/errors/user"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.timestamp").isNotEmpty())
            .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"))
            .andExpect(jsonPath("$.message").value(ErrorCode.USER_NOT_FOUND.getMessage()))
            .andExpect(jsonPath("$.details.userId").value(ID.toString()))
            .andExpect(jsonPath("$.exceptionType").value("UserNotFoundException"))
            .andExpect(jsonPath("$.status").value(404));
    }

    @ParameterizedTest
    @CsvSource({
        "channel, 400, PRIVATE_CHANNEL_UPDATE",
        "storage, 500, STORAGE_IO_ERROR",
        "invalid, 400, BAD_REQUEST",
        "missing, 404, RESOURCE_NOT_FOUND",
        "unexpected, 500, INTERNAL_SERVER_ERROR"
    })
    void matchesStatusAndHidesInternalMessages(String path, int statusCode, ErrorCode code) throws Exception {
        mvc.perform(get("/errors/{path}", path))
            .andExpect(status().is(statusCode))
            .andExpect(jsonPath("$.status").value(statusCode))
            .andExpect(jsonPath("$.code").value(code.name()))
            .andExpect(jsonPath("$.message").value(code.getMessage()))
            .andExpect(jsonPath("$.details").isMap())
            .andExpect(jsonPath("$.exceptionType").isNotEmpty())
            .andExpect(jsonPath("$.timestamp").isNotEmpty())
            .andExpect(content().string(not(containsString("secret"))));
    }

    @RestController
    static class TestController {
        @GetMapping("/errors/{path}")
        public void fail(@PathVariable("path") String path) {
            switch (path) {
                case "user" -> throw new UserNotFoundException(ID);
                case "channel" -> throw new PrivateChannelUpdateException(ID);
                case "storage" -> throw new StorageIOException(new IOException("secret"));
                case "invalid" -> throw new IllegalArgumentException("secret");
                case "missing" -> throw new NoSuchElementException("secret");
                default -> throw new IllegalStateException("secret");
            }
        }
    }
}
