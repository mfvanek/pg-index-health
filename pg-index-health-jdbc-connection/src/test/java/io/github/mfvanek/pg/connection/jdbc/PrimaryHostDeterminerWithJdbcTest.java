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

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.PrimaryHostDeterminer;
import io.github.mfvanek.pg.connection.PrimaryHostDeterminerImpl;
import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.jdbc.support.DatabaseAwareTestBase;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PrimaryHostDeterminerWithJdbcTest extends DatabaseAwareTestBase {

    private final PrimaryHostDeterminer primaryHostDeterminer = new PrimaryHostDeterminerImpl();
    private final PgHost localhost = PgHostImpl.ofUrl("jdbc:postgresql://localhost:5432");

    @Test
    void isPrimary() {
        final PgConnection pgConnection = JdbcPgConnection.of(getDataSource(), localhost);
        assertThat(primaryHostDeterminer.isPrimary(pgConnection)).isTrue();
    }

    @Test
    void isPrimaryWithExecutionError() throws SQLException {
        final DataSource dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenThrow(new SQLException("bad connection"));
        final PgConnection pgConnection = JdbcPgConnection.of(dataSource, localhost);
        assertThatThrownBy(() -> primaryHostDeterminer.isPrimary(pgConnection))
            .isInstanceOf(PgSqlException.class)
            .hasMessage("bad connection")
            .hasCauseInstanceOf(SQLException.class)
            .hasRootCauseMessage("bad connection");
    }
}
