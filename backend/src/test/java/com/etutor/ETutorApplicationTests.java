package com.etutor;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class ETutorApplicationTests extends AbstractIntegrationTest {

    @Test
    void contextLoadsAndFlywayAppliesV1() {
        // Verifies Spring context starts, Testcontainers Postgres boots,
        // Flyway applies V1__init_schema.sql, and Hibernate validates the schema.
    }
}
