package com.sprint.mission.discodeit.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.info.Info;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DiscodeitInfoContributorTest {

    @Test
    void reportsActiveSettingsWithoutDatabaseCredentials() {
        MockEnvironment environment = new MockEnvironment()
            .withProperty("spring.datasource.url",
                "jdbc:postgresql://user:secret@db:5432/chat?user=user&password=secret&ssl=true")
            .withProperty("spring.datasource.username", "user")
            .withProperty("spring.datasource.password", "secret")
            .withProperty("spring.datasource.driver-class-name", "org.postgresql.Driver")
            .withProperty("spring.jpa.hibernate.ddl-auto", "none")
            .withProperty("discodeit.storage.type", "local")
            .withProperty("discodeit.storage.local.root-path", "uploads")
            .withProperty("spring.servlet.multipart.max-file-size", "2MB")
            .withProperty("spring.servlet.multipart.max-request-size", "8MB");
        Info.Builder builder = new Info.Builder();

        new DiscodeitInfoContributor(environment).contribute(builder);

        Info info = builder.build();
        assertThat(info.get("datasource")).isEqualTo(Map.of(
            "url", "jdbc:postgresql://db:5432/chat",
            "driver-class-name", "org.postgresql.Driver"
        ));
        assertThat(info.get("jpa")).isEqualTo(Map.of("ddl-auto", "none"));
        assertThat(info.get("storage")).isEqualTo(Map.of("type", "local", "path", "uploads"));
        assertThat(info.get("multipart")).isEqualTo(Map.of("max-file-size", "2MB", "max-request-size", "8MB"));
    }
}
