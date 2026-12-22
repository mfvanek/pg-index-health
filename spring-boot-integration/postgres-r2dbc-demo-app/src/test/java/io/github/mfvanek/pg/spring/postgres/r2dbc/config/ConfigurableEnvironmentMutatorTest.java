/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.postgres.r2dbc.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.mock.env.MockEnvironment;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static io.github.mfvanek.pg.spring.postgres.r2dbc.config.ConfigurableEnvironmentMutator.R2DBC_URL_PROP_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ConfigurableEnvironmentMutatorTest {

    private final PostgreSQLContainer postgreSQLContainer = mock(PostgreSQLContainer.class);

    @Test
    void shouldNotAddPropIfExist() {
        final MockEnvironment environment = new MockEnvironment();
        environment.setProperty(R2DBC_URL_PROP_NAME, "url");

        assertThat(ConfigurableEnvironmentMutator.addR2dbcUrlIfNeed(postgreSQLContainer, environment))
            .isFalse();
        assertThat(environment.getProperty(R2DBC_URL_PROP_NAME)).isEqualTo("url");
    }

    @Test
    void shouldNotAddPropIfInvalidType() {
        final Environment environment = mock(Environment.class);
        when(environment.getProperty(anyString())).thenReturn(null);

        assertThat(ConfigurableEnvironmentMutator.addR2dbcUrlIfNeed(postgreSQLContainer, environment))
            .isFalse();
    }

    @Test
    void shouldAddProperty() {
        final MockEnvironment environment = new MockEnvironment();
        when(postgreSQLContainer.getHost()).thenReturn("localhost");
        when(postgreSQLContainer.getFirstMappedPort()).thenReturn(32_768);
        when(postgreSQLContainer.getDatabaseName()).thenReturn("demo");

        assertThat(ConfigurableEnvironmentMutator.addR2dbcUrlIfNeed(postgreSQLContainer, environment))
            .isTrue();
        assertThat(environment.getProperty(R2DBC_URL_PROP_NAME)).isEqualTo("r2dbc:postgresql://localhost:32768/demo");
    }
}
