/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection;

import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.query.DbRow;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.connection.support.DatabaseAwareTestBase;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PrimaryHostDeterminerImplTest extends DatabaseAwareTestBase {

    private final PrimaryHostDeterminer primaryHostDeterminer = new PrimaryHostDeterminerImpl();
    private final PgHost localhost = PgHostImpl.ofUrl("jdbc:postgresql://localhost:5432");

    @Test
    void isPrimary() {
        try (LogsCaptor ignored = new LogsCaptor(PrimaryHostDeterminerImpl.class, Level.FINEST)) {
            final PgConnection pgConnection = PgConnectionImpl.of(getDataSource(), localhost);
            assertThat(primaryHostDeterminer.isPrimary(pgConnection)).isTrue();
        }
    }

    @Test
    void isPrimaryWithExecutionError() throws SQLException {
        final DataSource dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenThrow(new SQLException("bad connection"));
        final PgConnection pgConnection = PgConnectionImpl.of(dataSource, localhost);
        assertThatThrownBy(() -> primaryHostDeterminer.isPrimary(pgConnection))
            .isInstanceOf(PgSqlException.class)
            .hasMessage("bad connection")
            .hasCauseInstanceOf(SQLException.class)
            .hasRootCauseMessage("bad connection");
    }

    @Test
    void isPrimaryShouldReturnFalseForReplica() {
        final PgConnection replica = mock(PgConnection.class);
        when(replica.getHost()).thenReturn(localhost);
        final DbRow row = mock(DbRow.class);
        when(row.getBoolean("is_primary")).thenReturn(Boolean.FALSE);
        when(replica.executeQuery(any(), any()))
            .thenAnswer(invocation -> List.of(invocation.<DbRowExtractor<Boolean>>getArgument(1).extractData(row)));
        assertThat(primaryHostDeterminer.isPrimary(replica)).isFalse();
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void withInvalidArgument() {
        assertThatThrownBy(() -> primaryHostDeterminer.isPrimary(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("pgConnection cannot be null");
    }

    @Test
    void isPrimaryForSecondaryHost() {
        final String readUrl = String.format(Locale.ROOT, """
            jdbc:postgresql://localhost:%d/postgres?\
            prepareThreshold=0&preparedStatementCacheQueries=0&targetServerType=secondary""", getPort());
        final PgConnection secondary = PgConnectionImpl.of(getDataSource(), PgHostImpl.ofUrl(readUrl));
        assertThat(secondary).isNotNull();
        assertThat(primaryHostDeterminer.isPrimary(secondary)).isFalse();
    }
}
