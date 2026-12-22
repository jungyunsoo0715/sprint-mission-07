package com.sprint.mission.discodeit.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.SpringBootVersion;
import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class DiscodeitInfoContributor implements InfoContributor {

    private final Environment environment;

    @Override
    public void contribute(Info.Builder builder) {
        builder.withDetail("java", Map.of("version", Runtime.version().feature()))
            .withDetail("spring-boot", Map.of("version", SpringBootVersion.getVersion()))
            .withDetail("datasource", Map.of(
                "url", withoutCredentials(environment.getRequiredProperty("spring.datasource.url")),
                "driver-class-name", environment.getRequiredProperty("spring.datasource.driver-class-name")
            ))
            .withDetail("jpa", Map.of(
                "ddl-auto", environment.getRequiredProperty("spring.jpa.hibernate.ddl-auto")
            ))
            .withDetail("storage", Map.of(
                "type", environment.getRequiredProperty("discodeit.storage.type"),
                "path", environment.getRequiredProperty("discodeit.storage.local.root-path")
            ))
            .withDetail("multipart", Map.of(
                "max-file-size", environment.getRequiredProperty("spring.servlet.multipart.max-file-size"),
                "max-request-size", environment.getRequiredProperty("spring.servlet.multipart.max-request-size")
            ));
    }

    private String withoutCredentials(String url) {
        // JDBC URL의 쿼리 파라미터와 호스트 앞의 인증 정보는 공개하지 않는다.
        return url.split("\\?", 2)[0].replaceFirst("://[^/]*@", "://");
    }
}
