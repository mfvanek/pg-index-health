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

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.logging.Level;
import java.util.logging.LogRecord;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("fast")
class JdbcPgConnectionFactoryTest {

    private final JdbcPgConnectionFactory pgConnectionFactory = new JdbcPgConnectionFactory();

    @Test
    void forUrlTest() {
        try (LogsCaptor logsCaptor = new LogsCaptor(JdbcPgConnectionFactory.class, Level.FINEST)) {
            final PgConnection pgConnection = pgConnectionFactory.forUrl(
                "jdbc:postgresql://localhost:5432/postgres?prepareThreshold=0&password=secret&preparedStatementCacheQueries=0", "postgres", "postgres");
            assertThat(pgConnection)
                .isNotNull()
                .extracting(c -> c.getHost().getPgUrl())
                .isEqualTo("jdbc:postgresql://localhost:5432/postgres?prepareThreshold=0&password=secret&preparedStatementCacheQueries=0");
            assertThat(logsCaptor.getLogs())
                .extracting(LogRecord::getMessage)
                .containsExactly("Creating PgConnection with pgUrl = " +
                    "jdbc:postgresql://localhost:5432/postgres?prepareThreshold=0&password=*****&preparedStatementCacheQueries=0, " +
                    "userName = postgres, password = *****");
        }
    }
}
