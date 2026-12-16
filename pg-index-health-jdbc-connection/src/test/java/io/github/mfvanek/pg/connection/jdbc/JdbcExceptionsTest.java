/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.jdbc;

import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("fast")
class JdbcExceptionsTest {

    @Test
    void privateConstructor() {
        assertThatThrownBy(() -> TestUtils.invokePrivateConstructor(JdbcExceptions.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void wrapShouldKeepMessageSqlStateAndCause() {
        final SQLException cause = new SQLException("relation does not exist", "42P01");
        final PgSqlException exception = JdbcExceptions.wrap(cause);

        assertThat(exception)
            .hasMessage("relation does not exist")
            .hasCause(cause);
        assertThat(exception.getSqlState())
            .isEqualTo("42P01");
    }
}
