/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.health.checks.management;

import io.github.mfvanek.pg.connection.HighAvailabilityPgConnection;
import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.jdbc.JdbcPgConnection;
import io.github.mfvanek.pg.core.statistics.StatisticsMaintenanceOnHost;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.function.Function;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@Tag("fast")
class DatabaseManagementImplUnitTest {

    private final HighAvailabilityPgConnection haPgConnectionMock = mock(HighAvailabilityPgConnection.class);

    @SuppressWarnings("ConstantConditions")
    @Test
    void shouldThrowExceptionWhenInvalidArgumentsArePassed() {
        assertThatThrownBy(() -> new DatabaseManagementImpl(null, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("haPgConnection cannot be null");

        assertThatThrownBy(() -> new DatabaseManagementImpl(haPgConnectionMock, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("statisticsOnHostFactory cannot be null");
    }

    @Test
    void resetStatisticsShouldAggregateResultsFromAllHosts() {
        final StatisticsMaintenanceOnHost firstStatisticsMock = mock(StatisticsMaintenanceOnHost.class);
        final StatisticsMaintenanceOnHost secondStatisticsMock = mock(StatisticsMaintenanceOnHost.class);
        final DataSource dataSourceMock = mock(DataSource.class);
        final PgConnection firstConnection = JdbcPgConnection.of(dataSourceMock, PgHostImpl.ofUrl("jdbc:postgresql://primary:6432"));
        final PgConnection secondConnection = JdbcPgConnection.of(dataSourceMock, PgHostImpl.ofUrl("jdbc:postgresql://secondary:6432"));
        final Function<PgConnection, StatisticsMaintenanceOnHost> statisticsOnHostFactory = pgConnection -> {
            if (pgConnection.equals(firstConnection)) {
                return firstStatisticsMock;
            }
            return secondStatisticsMock;
        };
        final DatabaseManagement management = new DatabaseManagementImpl(haPgConnectionMock, statisticsOnHostFactory);
        when(haPgConnectionMock.getConnectionsToAllHostsInCluster())
            .thenReturn(Set.of(firstConnection, secondConnection));

        // False on all hosts
        when(firstStatisticsMock.resetStatistics()).thenReturn(Boolean.FALSE);
        when(secondStatisticsMock.resetStatistics()).thenReturn(Boolean.FALSE);
        assertThat(management.resetStatistics())
            .isFalse();
        verify(firstStatisticsMock, times(1)).resetStatistics();
        verify(secondStatisticsMock, times(1)).resetStatistics();
        verifyNoMoreInteractions(firstStatisticsMock, secondStatisticsMock);

        // True on all hosts
        when(firstStatisticsMock.resetStatistics()).thenReturn(Boolean.TRUE);
        when(secondStatisticsMock.resetStatistics()).thenReturn(Boolean.TRUE);
        assertThat(management.resetStatistics())
            .isTrue();
        verify(firstStatisticsMock, times(2)).resetStatistics();
        verify(secondStatisticsMock, times(2)).resetStatistics();
        verifyNoMoreInteractions(firstStatisticsMock, secondStatisticsMock);
    }
}
