/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.postgres.r2dbc.tc.url;

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.core.checks.common.DatabaseCheckOnHost;
import io.github.mfvanek.pg.core.checks.common.Diagnostic;
import io.github.mfvanek.pg.model.dbobject.DbObject;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.List;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

// Not a Testcontainers URL: for it the host is obtained from the database, so the test would pass without the connection details
@SpringBootTest(properties = "spring.r2dbc.url=r2dbc:postgresql://host-from-property:5432/demo")
@ActiveProfiles("test")
class ServiceConnectionTest {

    @Autowired
    private Environment environment;

    @Autowired
    private PostgreSQLContainer container;

    @Autowired
    private PgConnection pgConnection;

    @Autowired
    private List<DatabaseCheckOnHost<? extends @NonNull DbObject>> checks;

    @Test
    void checksShouldUseHostOfContainerInsteadOfUrlProperty() {
        assertThat(environment.getProperty("spring.r2dbc.url"))
            .isEqualTo("r2dbc:postgresql://host-from-property:5432/demo");

        assertThat(pgConnection.getHost().getPgUrl())
            .isEqualTo("r2dbc:postgresql://" + container.getHost() + ':' + container.getFirstMappedPort() + "/demo_with_service_connection");

        assertThat(checks)
            .hasSameSizeAs(Diagnostic.values());

        checks.stream()
            .filter(DatabaseCheckOnHost::isStatic)
            .forEach(c -> assertThat(c.check())
                .as(c.getName())
                .isEmpty());
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ContainerConfiguration {

        @Bean
        @ServiceConnection
        PostgreSQLContainer postgreSQLContainer() {
            final String pgVersion = Objects.requireNonNullElse(System.getenv("TEST_PG_VERSION"), "19.0");
            return new PostgreSQLContainer(DockerImageName.parse("postgres").withTag(pgVersion))
                .withDatabaseName("demo_with_service_connection");
        }
    }
}
