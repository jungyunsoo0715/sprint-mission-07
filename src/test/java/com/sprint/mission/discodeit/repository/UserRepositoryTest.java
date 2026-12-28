package com.sprint.mission.discodeit.repository;

import com.sprint.mission.discodeit.entity.BinaryContent;
import com.sprint.mission.discodeit.entity.User;
import com.sprint.mission.discodeit.entity.UserStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@EnableJpaAuditing
public class UserRepositoryTest {
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    private final User alice = new User("alice", "alice@example.com", "password", null);

    @Test
    void findByUsernameReturnsMatchingUser() {
        // given
        User bob = new User("bob", "bob@example.com", "password", null);
        userRepository.saveAllAndFlush(List.of(alice, bob));
        entityManager.clear();

        // when
        Optional<User> result = userRepository.findByUsername("bob");

        // then
        assertThat(result).hasValueSatisfying(user -> {
            assertThat(user.getId()).isEqualTo(bob.getId());
            assertThat(user.getCreatedAt()).isNotNull();
        });
    }

    @Test
    void findByUsernameReturnsEmptyWhenUsernameIsNotRegistered() {
        // given
        userRepository.saveAndFlush(alice);

        // when
        Optional<User> result = userRepository.findByUsername("bob");

        // then
        assertThat(result).isEmpty();
    }

    @Test
    void existsByEmailReturnsTrueWhenEmailIsRegistered() {
        // given
        userRepository.saveAndFlush(alice);

        // when
        boolean exists = userRepository.existsByEmail("alice@example.com");

        // then
        assertThat(exists).isTrue();
    }

    @Test
    void existsByEmailReturnsFalseWhenEmailIsNotRegistered() {
        // given
        userRepository.saveAndFlush(alice);

        // when
        boolean exists = userRepository.existsByEmail("bob@example.com");

        // then
        assertThat(exists).isFalse();
    }

    @Test
    void existsByUsernameReturnsTrueWhenUsernameIsRegistered() {
        // given
        userRepository.saveAndFlush(alice);

        // when
        boolean exists = userRepository.existsByUsername("alice");

        // then
        assertThat(exists).isTrue();
    }

    @Test
    void existsByUsernameReturnsFalseWhenUsernameIsNotRegistered() {
        // given
        userRepository.saveAndFlush(alice);

        // when
        boolean exists = userRepository.existsByUsername("bob");

        // then
        assertThat(exists).isFalse();
    }

    @Test
    void findAllWithProfileAndStatusLoadsUsersWithAndWithoutProfiles() {
        // given
        BinaryContent profile = new BinaryContent("bob.png", 100L, "image/png");
        User bob = new User("bob", "bob@example.com", "password", profile);
        // UserStatus 생성자가 사용자와 접속 상태를 양방향으로 연결한다.
        new UserStatus(alice, Instant.EPOCH);
        new UserStatus(bob, Instant.EPOCH.plusSeconds(1));
        userRepository.saveAllAndFlush(List.of(alice, bob));
        entityManager.clear();

        // when
        List<User> users = userRepository.findAllWithProfileAndStatus();

        // 추가 조회 없이도 함께 가져온 프로필과 접속 상태를 읽을 수 있어야 한다.
        entityManager.clear();

        // then
        assertThat(users).satisfiesExactlyInAnyOrder(
            user -> {
                assertThat(user.getId()).isEqualTo(alice.getId());
                assertThat(user.getProfile()).isNull();
                assertThat(user.getStatus().getLastActiveAt()).isEqualTo(Instant.EPOCH);
            },
            user -> {
                assertThat(user.getId()).isEqualTo(bob.getId());
                assertThat(user.getProfile()).isNotNull();
                assertThat(user.getProfile().getFileName()).isEqualTo("bob.png");
                assertThat(user.getStatus().getLastActiveAt()).isEqualTo(Instant.EPOCH.plusSeconds(1));
            }
        );
    }

    @Test
    void findAllWithProfileAndStatusExcludesUsersWithoutStatus() {
        // given
        new UserStatus(alice, Instant.EPOCH);
        User bob = new User("bob", "bob@example.com", "password", null);
        userRepository.saveAllAndFlush(List.of(alice, bob));
        entityManager.clear();

        // when
        List<User> users = userRepository.findAllWithProfileAndStatus();

        // then
        assertThat(users).extracting(User::getId).containsExactly(alice.getId());
    }
}
