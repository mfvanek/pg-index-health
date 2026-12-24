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

import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.logging.Level;

import static io.github.mfvanek.pg.connection.support.PgConnectionMocks.connectionTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@Tag("fast")
class PrimaryHostDeterminerImplTest {

    private final PrimaryHostDeterminer primaryHostDeterminer = new PrimaryHostDeterminerImpl();

    @Test
    void isPrimary() {
        try (LogsCaptor ignored = new LogsCaptor(PrimaryHostDeterminerImpl.class, Level.FINEST)) {
            final PgConnection primary = connectionTo("jdbc:postgresql://localhost:5432", true);
            assertThat(primaryHostDeterminer.isPrimary(primary)).isTrue();
            verify(primary).executeQuery(any(), eq(Map.of()), any(), eq(Duration.ofSeconds(10L)));
        }
    }

    @Test
    void isPrimaryShouldReturnFalseForReplica() {
        final PgConnection replica = connectionTo("jdbc:postgresql://localhost:5432", false);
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
        final PgConnection secondary = connectionTo("""
            jdbc:postgresql://localhost:5432/postgres?\
            prepareThreshold=0&preparedStatementCacheQueries=0&targetServerType=secondary""", true);
        assertThat(primaryHostDeterminer.isPrimary(secondary)).isFalse();
        verify(secondary, never()).executeQuery(any(), any(), any(), any());
    }
}
