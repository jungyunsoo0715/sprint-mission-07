package com.sprint.mission.discodeit.service.basic;

import com.sprint.mission.discodeit.dto.request.UserCreateRequest;
import com.sprint.mission.discodeit.dto.request.UserUpdateRequest;
import com.sprint.mission.discodeit.entity.BinaryContent;
import com.sprint.mission.discodeit.entity.User;
import com.sprint.mission.discodeit.exception.user.UserAlreadyExistsException;
import com.sprint.mission.discodeit.exception.user.UserNotFoundException;
import com.sprint.mission.discodeit.mapper.UserMapper;
import com.sprint.mission.discodeit.repository.BinaryContentRepository;
import com.sprint.mission.discodeit.repository.UserRepository;
import com.sprint.mission.discodeit.repository.UserStatusRepository;
import com.sprint.mission.discodeit.storage.BinaryContentStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

// JUnit이 테스트 하는 과정에서 Mockito의 기능을 함께 사용할 수 있도록 연결한다.
@ExtendWith(MockitoExtension.class)
class BasicUserServiceTest {
    // Mockito가 테스트 객체 생성 후에, 해당 의존성을 주입 하기 때문에,
    // 의존성 필드에 final 키워드가 붙으면 안 됩니다.

    // 가짜 UserRepository 목 객체를 생성한다.
    // 이 객체를 실제 DB에 접근하지 않고 원하는 동작을 수행할 수 있다.
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserStatusRepository userStatusRepository;
    @Mock
    private UserMapper userMapper;
    @Mock
    private BinaryContentRepository binaryContentRepository;
    @Mock
    private BinaryContentStorage binaryContentStorage;
    // 테스트 대상 객체에, 의존성 목 객체를 주입하는 애너테이션
    @InjectMocks
    private BasicUserService userService;

    // ArgumentCaptor는 Mock 객체의 메서드에 전달된 인자를 가져오는 Mockito의 도구
    @Captor
    private ArgumentCaptor<User> userCaptor;

    @Test
    void createSuccess() {
        // given - 준비
        String username = "username";
        String email = "email@email.com";
        String password = "Password123!";

        UserCreateRequest request = new UserCreateRequest(username, email, password);
        given(userRepository.existsByUsername(username)).willReturn(false);
        given(userRepository.existsByEmail(email)).willReturn(false);

        // when - 실행
        userService.create(request, Optional.empty());

        // then - 검증
        // userCaptor.capture()는 save()에 전달되었던 User객체를 가져온다.
        // 서비스가 저장하려는 실제 User 객체가 올바르게 생성됐는지 확인하고 싶어서 ArgumentCaptor를 사용
        // userService.create() 를 호출했기 때문에 바로 아래 코드가 가능하다.
        // Mockito는 호출 기록과 전달된 인자를 기억한다. 즉, Mockito가 기록한 것을 가져온다.
        then(userRepository).should().save(userCaptor.capture());

        User capturedUser = userCaptor.getValue();

        assertThat(capturedUser.getUsername()).isEqualTo(username);
        assertThat(capturedUser.getEmail()).isEqualTo(email);
        assertThat(capturedUser.getPassword()).isEqualTo(password);
        assertThat(capturedUser.getProfile()).isNull();
        assertThat(capturedUser.getStatus()).isNotNull();
        assertThat(capturedUser.getStatus().getUser()).isSameAs(capturedUser);
        assertThat(capturedUser.getStatus().getLastActiveAt()).isNotNull();
    }

    @Test
    void createFailWhenEmailAlreadyExists() {
        // given - 준비
        String username = "username";
        String email = "email@email.com";
        String password = "Password123!";

        UserCreateRequest request = new UserCreateRequest(username, email, password);
        // 이메일이 중복되면 즉시 예외가 발생하니까 사용자 이름 검사까지 도달하지 않는다.
        // Mockito는 테스트 종료 시 설정해 놓고 사용하지 않은 Stubbing을 발견하면 예외를 발생시킴
        // given(userRepository.existsByUsername(username)).willReturn(false);
        given(userRepository.existsByEmail(email)).willReturn(true);

        // when & then - 실행 & 검증
        assertThatThrownBy(() -> userService.create(request, Optional.empty()))
                .isInstanceOf(UserAlreadyExistsException.class);

        then(userRepository).should(never()).save(any());
    }

    @Test
    void updateSuccess() {
        // given - 준비
        BinaryContent profile = new BinaryContent("profile.png", 100L, "image/png");
        User user = new User("oldUsername", "old@email.com", "oldPassword", profile);
        // JPA를 통해 저장하지 않으므로 조회에 사용할 ID를 직접 준비한다.
        UUID userId = UUID.randomUUID();

        String newUsername = "newUsername";
        String newEmail = "newemail@email.com";
        String newPassword = "newPassword";

        given(userRepository.findById(userId)).willReturn(Optional.of(user));
        given(userRepository.existsByUsername(newUsername)).willReturn(false);
        given(userRepository.existsByEmail(newEmail)).willReturn(false);

        UserUpdateRequest request = new UserUpdateRequest(newUsername, newEmail, newPassword);

        // when - 실행
        userService.update(userId, request, Optional.empty());

        // then - 검증
        assertThat(user.getUsername()).isEqualTo(newUsername);
        assertThat(user.getEmail()).isEqualTo(newEmail);
        assertThat(user.getPassword()).isEqualTo(newPassword);
        assertThat(user.getProfile()).isSameAs(profile);
    }

    @Test
    void updateFailWhenUserNotFound() {
        // given - 준비
        // JPA를 통해 저장하지 않으므로 조회에 사용할 ID를 직접 준비한다.
        UUID userId = UUID.randomUUID();

        String newUsername = "newUsername";
        String newEmail = "newemail@email.com";
        String newPassword = "newPassword";

        given(userRepository.findById(userId)).willReturn(Optional.empty());
        // given(userRepository.existsByUsername(newUsername)).willReturn(false);
        // given(userRepository.existsByEmail(newEmail)).willReturn(false);

        UserUpdateRequest request = new UserUpdateRequest(newUsername, newEmail, newPassword);

        // when & then - 실행 & 검증
        assertThatThrownBy(() -> userService.update(userId, request, Optional.empty()))
                .isInstanceOf(UserNotFoundException.class); // 발생한 예외가 기대한 타입인지 검증한다.
    }

    @Test
    void deleteSuccess() {
        // given - 준비
        UUID userId = UUID.randomUUID();
        given(userRepository.existsById(userId)).willReturn(true);

        // when - 실행
        // userService.delete() 호출 시, userRepository.existsById()를 사용한다.
        // userRepository는 Mock 객체이므로 실제 DB를 조회하지 않고
        // existsById() 호출 시 기본값인 false를 반환한다.
        // 따라서 사용자가 존재하는 상황을 가정하기 위해 true를 반환하도록 설정한다.
        userService.delete(userId);

        // then - 검증
        // Mockito는 Mock 객체의 메서드 호출 내역을 기록한다.
        // userRepository의 deleteById()가 해당 userId를 인자로
        // 정확히 한 번 호출되었는지 검증한다.
        // 즉, 사용자가 존재할 때 서비스를 통해 삭제를 요청하면,
        // 서비스는 해당 사용자의 ID로 Repository에 삭제를 한 번 요청해야 한다
        then(userRepository).should().deleteById(userId);
    }

    @Test
    void deleteFailWhenUserNotFound() {
        // given
        UUID userId = UUID.randomUUID();
        given(userRepository.existsById(userId)).willReturn(false);

        // when & then

        // 서비스 메서드를 먼저 실행한 이후 삭제 요청이 있었는지를 확인해야하기 때문에
        // 이 메서드를 then() 보다 먼저 실행하게 한다.
        assertThatThrownBy(() -> userService.delete(userId))
                .isInstanceOf(UserNotFoundException.class); // 발생한 예외가 기대한 타입인지 검증한다.

        then(userRepository).should(never()).deleteById(any());
    }
}
