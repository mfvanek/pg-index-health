/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.exception;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("fast")
class PgSqlExceptionTest {

    @Test
    void shouldKeepMessageSqlStateAndCause() {
        final IllegalStateException cause = new IllegalStateException("driver error");
        final PgSqlException exception = new PgSqlException("query failed", "42P01", cause);

        assertThat(exception)
            .hasMessage("query failed")
            .hasCause(cause);
        assertThat(exception.getSqlState())
            .isEqualTo("42P01");
    }

    @Test
    void shouldAllowNullMessageAndSqlState() {
        final IllegalStateException cause = new IllegalStateException("driver error");
        final PgSqlException exception = new PgSqlException(null, null, cause);

        assertThat(exception)
            .hasMessage(null)
            .hasCause(cause);
        assertThat(exception.getSqlState())
            .isNull();
    }

    @SuppressWarnings("DataFlowIssue")
    @Test
    void shouldThrowExceptionWhenCauseIsNull() {
        assertThatThrownBy(() -> {
            throw new PgSqlException("query failed", "42P01", null);
        })
            .isInstanceOf(NullPointerException.class)
            .hasMessage("cause cannot be null");
    }
}
