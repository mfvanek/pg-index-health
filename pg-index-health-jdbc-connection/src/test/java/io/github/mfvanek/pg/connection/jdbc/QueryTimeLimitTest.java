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

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.temporal.ChronoUnit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("fast")
class QueryTimeLimitTest {

    private final Connection connection = mock(Connection.class);
    private final Statement statement = mock(Statement.class);

    @Test
    void shouldLimitQueryAndRestoreInitialNetworkTimeout() throws SQLException {
        try (QueryTimeLimit timeLimit = QueryTimeLimit.of(connection, Duration.ofMillis(1_500L))) {
            timeLimit.applyTo(statement);
            verify(statement).setQueryTimeout(2);
            verify(connection).setNetworkTimeout(any(), eq(11_500));
        }
        verify(connection).setNetworkTimeout(any(), eq(0));
    }

    @Test
    void shouldKeepShorterNetworkTimeout() throws SQLException {
        when(connection.getNetworkTimeout()).thenReturn(3_000);
        try (QueryTimeLimit timeLimit = QueryTimeLimit.of(connection, Duration.ofSeconds(1L))) {
            timeLimit.applyTo(statement);
            verify(statement).setQueryTimeout(1);
        }
        verify(connection, times(2)).setNetworkTimeout(any(), eq(3_000));
    }

    @Test
    void shouldNotRestoreNetworkTimeoutOfClosedConnection() throws SQLException {
        when(connection.isClosed()).thenReturn(Boolean.TRUE);
        try (QueryTimeLimit timeLimit = QueryTimeLimit.of(connection, ChronoUnit.FOREVER.getDuration())) {
            timeLimit.applyTo(statement);
            verify(statement).setQueryTimeout(2_147_474);
        }
        verify(connection).setNetworkTimeout(any(), anyInt());
        verify(connection).setNetworkTimeout(any(), eq(Integer.MAX_VALUE));
    }
}
