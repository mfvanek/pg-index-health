/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.jdbc.factory;

import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import org.apache.commons.dbcp2.BasicDataSource;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("fast")
class PgConnectionHelperTest {

    @Test
    void privateConstructor() {
        assertThatThrownBy(() -> TestUtils.invokePrivateConstructor(PgConnectionHelper.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void createDataSource() {
        final DataSource dataSource = PgConnectionHelper.createDataSource(getWriteUrl(), "postgres_user", "postgres_pwd");
        assertThat(dataSource)
            .isNotNull()
            .isInstanceOfSatisfying(BasicDataSource.class, ds -> {
                assertThat(ds.getDriverClassName()).isEqualTo("org.postgresql.Driver");
                assertThat(ds.getUserName()).isEqualTo("postgres_user");
                assertThat(ds.getPassword()).isEqualTo("postgres_pwd");
                assertThat(ds.getValidationQuery()).isNull();
                assertThat(ds.getValidationQueryTimeoutDuration()).isEqualTo(Duration.ofSeconds(5L));
                assertThat(ds).extracting("connectionProperties").isEqualTo(Map.of("loginTimeout", "10"));
                assertThat(ds.getMaxTotal()).isEqualTo(1);
                assertThat(ds.getMaxIdle()).isEqualTo(1);
                assertThat(ds.getMaxOpenPreparedStatements()).isEqualTo(1);
                assertThat(ds.getUrl())
                    .isNotBlank()
                    .startsWith("jdbc:postgresql://localhost");
            });
    }

    @Test
    void createDataSourceShouldRejectInvalidUrls() {
        assertThatThrownBy(() -> PgConnectionHelper.createDataSource("r2dbc:postgresql://localhost:6432/postgres", "postgres_user", "postgres_pwd"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
        assertThatThrownBy(() -> PgConnectionHelper.createDataSource(" ", "postgres_user", "postgres_pwd"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot be blank");
        assertThatThrownBy(() -> PgConnectionHelper.createDataSource("jdbc:postgresql://localhost:6432?password=secret", "postgres_user", "postgres_pwd"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl must contain exactly one '/' after the hosts: jdbc:postgresql://host:port/database");
        assertThatThrownBy(() -> PgConnectionHelper.createDataSource("jdbc:postgresql://localhost:6432/a/b?password=secret", "postgres_user", "postgres_pwd"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl must contain exactly one '/' after the hosts: jdbc:postgresql://host:port/database");
        assertThatThrownBy(() -> PgConnectionHelper.createDataSource("jdbc:postgresql://localhost:6432/postgres?password=100%secret", "postgres_user", "postgres_pwd"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl contains '%' that is not a part of an escape sequence: use %25 instead");
    }

    private String getWriteUrl() {
        return String.format(Locale.ROOT, "jdbc:postgresql://localhost:%d/postgres?prepareThreshold=0&preparedStatementCacheQueries=0", 6432);
    }
}
