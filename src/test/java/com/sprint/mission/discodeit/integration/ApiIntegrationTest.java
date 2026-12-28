package com.sprint.mission.discodeit.integration;

import com.sprint.mission.discodeit.entity.Channel;
import com.sprint.mission.discodeit.entity.ChannelType;
import com.sprint.mission.discodeit.entity.Message;
import com.sprint.mission.discodeit.entity.User;
import com.sprint.mission.discodeit.entity.UserStatus;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@SpringBootTest(properties = "spring.datasource.name=discodeit-integration")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
abstract class ApiIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    EntityManager entityManager;

    User saveUser(String username) {
        User user = new User(username, username + "@example.com", "password", null);
        // 실제 가입 과정처럼 접속 상태를 연결해야 목록과 메시지 작성자 조회에 포함된다.
        new UserStatus(user, Instant.now());
        entityManager.persist(user);
        return user;
    }

    Channel savePublicChannel(String name) {
        Channel channel = new Channel(ChannelType.PUBLIC, name, "description");
        entityManager.persist(channel);
        return channel;
    }

    Message saveMessage(Channel channel, User author, String content) {
        Message message = new Message(content, channel, author, List.of());
        entityManager.persist(message);
        return message;
    }

    MockMultipartFile jsonPart(String name, Object request) {
        return new MockMultipartFile(name, "", APPLICATION_JSON_VALUE, objectMapper.writeValueAsBytes(request));
    }

    void flushAndClear() {
        // 변경 사항을 DB에 반영하고 다음 조회에서 1차 캐시의 객체를 재사용하지 않도록 한다.
        entityManager.flush();
        entityManager.clear();
    }
}
