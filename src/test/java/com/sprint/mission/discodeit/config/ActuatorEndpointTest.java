package com.sprint.mission.discodeit.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.endpoint.OperationType;
import org.springframework.boot.actuate.endpoint.web.WebEndpointsSupplier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class ActuatorEndpointTest {

    private MockMvc mvc;

    @BeforeEach
    void setUp(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void exposesOnlyFourReadOnlyEndpoints(@Autowired WebEndpointsSupplier supplier) {
        assertThat(supplier.getEndpoints())
            .extracting(endpoint -> endpoint.getEndpointId().toString())
            .containsExactlyInAnyOrder("health", "info", "metrics", "loggers");
        supplier.getEndpoints().forEach(endpoint ->
            assertThat(endpoint.getOperations()).allMatch(operation -> operation.getType() == OperationType.READ));
    }

    @Test
    void reportsBuildRuntimeAndConfiguration() throws Exception {
        mvc.perform(get("/actuator/info"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.build.name").value("Discodeit"))
            .andExpect(jsonPath("$.build.version").value("1.7.0"))
            .andExpect(jsonPath("$.java.version").value(17))
            .andExpect(jsonPath("$.spring-boot.version").value("4.1.1"))
            .andExpect(jsonPath("$.datasource.url").isNotEmpty())
            .andExpect(jsonPath("$.datasource.driver-class-name").value("org.postgresql.Driver"))
            .andExpect(jsonPath("$.datasource.username").doesNotExist())
            .andExpect(jsonPath("$.datasource.password").doesNotExist())
            .andExpect(jsonPath("$.jpa.ddl-auto").value("validate"))
            .andExpect(jsonPath("$.storage.type").value("local"))
            .andExpect(jsonPath("$.storage.path").isNotEmpty())
            .andExpect(jsonPath("$.multipart.max-file-size").value("10MB"))
            .andExpect(jsonPath("$.multipart.max-request-size").value("30MB"));
    }

    @Test
    void reportsHealthMetricsAndLoggers() throws Exception {
        mvc.perform(get("/actuator/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/metrics"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.names").value(hasItem("jvm.memory.used")));
        mvc.perform(get("/actuator/loggers"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.loggers['com.sprint.mission.discodeit'].effectiveLevel").isNotEmpty());
    }
}
