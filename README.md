# Discodeit · 코드잇 스프린트 미션 07

Discodeit은 채널에서 메시지와 파일을 주고받는 Spring Boot 애플리케이션입니다.
개발 환경과 운영 환경의 데이터베이스 연결 정보와 서버 포트를 Spring 프로파일로 분리했습니다.

## 프로파일별 설정

Spring Boot는 [공통 설정](src/main/resources/application.yaml)과 활성 프로파일의 설정을 함께 읽습니다.
아래 표에서 `${...}`는 실행 환경에서 값을 받아오는 항목입니다.

| 항목 | [개발 환경](src/main/resources/application-dev.yaml) | [운영 환경](src/main/resources/application-prod.yaml) |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `dev` | `prod` |
| 서버 포트 | `8080` | `${SERVER_PORT}` |
| DB 연결 주소 | `jdbc:postgresql://localhost:5432/discodeit` | `${DB_URL}` |
| DB 사용자 | `discodeit_user` | `${DB_USERNAME}` |
| DB 비밀번호 | `${DB_PASSWORD}` | `${DB_PASSWORD}` |

운영 환경에서는 `DB_URL`에 호스트, 포트, 데이터베이스 이름을 포함한 PostgreSQL JDBC URL을 지정합니다.
`SERVER_PORT`에는 애플리케이션이 HTTP 요청을 받을 포트 번호를 지정합니다.

## 로컬 실행

[JDK 17과 Spring Boot 4.1.1](build.gradle)을 사용합니다. Gradle은 저장소에 포함된 [Gradle Wrapper](gradle/wrapper/gradle-wrapper.properties)로 실행합니다.
아래 명령은 macOS의 zsh에서 프로젝트 루트를 기준으로 실행합니다.

**이미 DataGrip이나 psql에서 테이블 7개를 확인했다면 [3단계](#run-dev)부터 진행합니다.**

### 1. PostgreSQL 17 설치 및 시작

```sh
brew install postgresql@17
brew services start postgresql@17
export PATH="$(brew --prefix postgresql@17)/bin:$PATH"
pg_isready -h localhost -p 5432
```

`accepting connections`가 표시되면 서버가 연결을 받을 수 있습니다.

### 2. 개발용 데이터베이스 초기화

새 로컬 환경에서 한 번만 진행합니다. 먼저 터미널에서 `psql -d postgres`로 접속합니다.
사용자와 데이터베이스를 만들 권한이 있는 계정으로 다음 명령을 실행합니다.

```sql
CREATE USER discodeit_user;
\password discodeit_user
CREATE DATABASE discodeit OWNER discodeit_user;
\q
```

`\password`에서 새 비밀번호를 두 번 입력합니다. 이 비밀번호를 3단계의 `DB_PASSWORD`에 사용합니다.

터미널로 돌아와 `discodeit_user` 계정으로 [schema.sql](src/main/resources/schema.sql)을 실행합니다.
공통 설정의 `ddl-auto: validate`에 따라 Hibernate는 시작할 때 스키마를 검사하며 테이블을 자동으로 만들지 않습니다.

```sh
psql -h localhost -U discodeit_user -d discodeit -v ON_ERROR_STOP=1 -1 -f src/main/resources/schema.sql
psql -h localhost -U discodeit_user -d discodeit -c '\dt'
```

`public` 스키마에 다음 7개 테이블이 있는지 확인합니다.

| 기능 | 테이블 |
| --- | --- |
| 사용자와 접속 상태 | `users`, `user_statuses` |
| 채널, 메시지와 읽음 상태 | `channels`, `messages`, `read_statuses` |
| 파일 정보와 메시지 첨부 관계 | `binary_contents`, `message_attachments` |

DataGrip에서도 같은 호스트, 포트, 데이터베이스 이름과 계정으로 접속해 `public → tables`에서 확인할 수 있습니다.

<a id="run-dev"></a>

### 3. 개발 프로파일로 실행

IntelliJ IDEA와 터미널 중 한 가지 방법을 선택합니다. 실제 비밀번호는 저장소에 커밋하지 않습니다.

#### IntelliJ IDEA

1. **Run → Edit Configurations**에서 `DiscodeitApplication` 실행 구성을 선택합니다.
2. **Environment variables**를 엽니다. 항목이 보이지 않으면 **Modify options**에서 활성화합니다.
3. `SPRING_PROFILES_ACTIVE`에 `dev`를 지정합니다.
4. `DB_PASSWORD`에 `discodeit_user`의 비밀번호를 입력합니다.
5. **Apply → OK**로 저장한 뒤 해당 실행 구성을 실행합니다.

#### 터미널 (zsh)

다음 명령은 비밀번호를 화면에 표시하지 않고 입력받습니다. 환경 변수는 괄호 안에서 실행하는 명령에만 적용됩니다.

```zsh
(
  export SPRING_PROFILES_ACTIVE=dev
  read -rs 'DB_PASSWORD?PostgreSQL password: ' || exit 1
  echo
  export DB_PASSWORD
  ./gradlew bootRun
)
```

### 4. 실행 확인

- 시작 로그에서 활성 프로파일이 `dev`이고 Tomcat 포트가 `8080`인지 확인합니다.
- 브라우저에서 [Discodeit](http://localhost:8080)을 열어 화면이 표시되는지 확인합니다.
- 스키마 검증 오류가 발생하면 접속한 데이터베이스가 `discodeit`인지 확인한 뒤 2단계의 테이블 목록과 비교합니다.

### 5. Actuator로 서버 상태 확인

개발 서버를 실행한 뒤 아래 주소를 브라우저에서 엽니다.

| 주소 | 확인할 내용 |
| --- | --- |
| [health](http://localhost:8080/actuator/health) | 서버와 DB가 정상일 때 `status`가 `UP`인지 확인합니다. |
| [info](http://localhost:8080/actuator/info) | `build`의 이름과 버전, Java와 Spring Boot 버전, 데이터소스·JPA·저장소·업로드 설정을 확인합니다. |
| [metrics](http://localhost:8080/actuator/metrics) | 지표 목록에서 `jvm.memory.used`를 찾고 [메모리 사용량](http://localhost:8080/actuator/metrics/jvm.memory.used)을 조회합니다. |
| [loggers](http://localhost:8080/actuator/loggers) | `com.sprint.mission.discodeit`의 `effectiveLevel`이 개발 환경에서 `DEBUG`, 운영 환경에서 `INFO`인지 확인합니다. |

## 운영 환경에서 확인할 사항

Actuator는 읽기 전용이며 별도 인증을 적용하지 않았습니다. DB 주소와 저장 경로, 로거 목록이 보이므로 배포 전 관리 경로(`/actuator`, `/actuator/**`)에 접근할 수 있는 대상을 제한합니다.

공통 설정은 SQL과 바인딩 값을 로그에 출력합니다. 운영 환경에서는 민감한 값이 기록되지 않도록 로그 수준을 조정합니다.
업로드한 파일은 기본적으로 실행 디렉터리의 `.discodeit/storage`에 저장하므로 배포 후에도 파일이 유지되는지 확인합니다.
