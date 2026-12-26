/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.testing;

import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import io.github.mfvanek.pg.connection.jdbc.fixtures.support.PostgresVersionReader;
import org.apache.commons.dbcp2.BasicDataSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PostgreSqlClusterWrapperTest {

    @Test
    void shouldWork() {
        // The version has priority over the tag of the image
        try (PostgreSqlClusterWrapper cluster = PostgreSqlClusterWrapper.builder()
            .withUsername("user")
            .withPassword("password")
            .withDatabaseName("test_db_with_repmgr")
            .withPostgresVersion("17.6.0")
            .withDockerImageName("docker.io/bitnamilegacy/postgresql-repmgr:17.1.0")
            .build();
             LogsCaptor logsCaptor = new LogsCaptor(PostgreSqlClusterWrapper.class)) {
            assertThat(cluster.getUsername())
                .isEqualTo("user");
            assertThat(cluster.getPassword())
                .isEqualTo("password");
            assertThat(cluster.getDataSourceForPrimary())
                .isInstanceOf(BasicDataSource.class);
            assertThat(cluster.getDataSourceForStandBy())
                .isInstanceOf(BasicDataSource.class)
                .isNotEqualTo(cluster.getDataSourceForPrimary());
            assertThat(PostgresVersionReader.readVersion(cluster.getDataSourceForPrimary()))
                .startsWith("17.6");
            assertThat(cluster.getFirstContainerJdbcUrl())
                .startsWith("jdbc:postgresql://")
                .contains("/test_db_with_repmgr");
            assertThat(cluster.getSecondContainerJdbcUrl())
                .startsWith("jdbc:postgresql://")
                .contains("/test_db_with_repmgr")
                .isNotEqualTo(cluster.getFirstContainerJdbcUrl());
            assertThat(cluster.getCommonUrlToPrimary())
                .startsWith("jdbc:postgresql://")
                .containsPattern("^.+/localhost:[0-9]{4,6},localhost:[0-9]{4,6}/.+$")
                .endsWith("/test_db_with_repmgr?connectTimeout=1&hostRecheckSeconds=2&socketTimeout=600&targetServerType=primary");
            assertThat(cluster.getFirstContainerR2dbcUrl())
                .matches("^r2dbc:postgresql://[^/]+:[0-9]{4,6}/test_db_with_repmgr$");
            assertThat(cluster.getSecondContainerR2dbcUrl())
                .matches("^r2dbc:postgresql://[^/]+:[0-9]{4,6}/test_db_with_repmgr$")
                .isNotEqualTo(cluster.getFirstContainerR2dbcUrl());
            assertThat(cluster.getCommonR2dbcUrlToPrimary())
                .matches("^r2dbc:postgresql:failover://[^/]+:[0-9]{4,6},[^/]+:[0-9]{4,6}/test_db_with_repmgr\\?connectTimeout=1s&hostRecheckTime=2s&targetServerType=primary$");

            assertThat(cluster.stopFirstContainer())
                .isTrue();
            assertThat(logsCaptor.getLogs())
                .anyMatch(l -> l.getMessage().contains("Waiting for standby will be promoted to primary"));
        }
    }

    @Test
    void builderWithDefaultFields() {
        assertThat(PostgreSqlClusterWrapper.builder())
            .satisfies(b -> {
                assertThat(b.getUsername()).isEqualTo("customuser");
                assertThat(b.getPassword()).isEqualTo("custompassword");
                assertThat(b.getDatabaseName()).isEqualTo("customdatabase");
            });
    }

    @SuppressWarnings("DataFlowIssue")
    @Test
    void builderWithInvalidArgs() {
        final PostgreSqlClusterWrapper.PostgreSqlClusterBuilder builder = PostgreSqlClusterWrapper.builder();
        assertThatThrownBy(() -> builder.withUsername(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("username cannot be null");
        assertThatThrownBy(() -> builder.withPassword(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("password cannot be null");
        assertThatThrownBy(() -> builder.withDatabaseName(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("databaseName cannot be null");
        assertThatThrownBy(() -> builder.withPostgresVersion(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("postgresVersion cannot be null");
        assertThatThrownBy(() -> builder.withDockerImageName(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("dockerImageName cannot be null");
    }
}
