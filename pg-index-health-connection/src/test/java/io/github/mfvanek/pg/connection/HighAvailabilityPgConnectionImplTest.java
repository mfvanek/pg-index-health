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
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.LogRecord;

import static io.github.mfvanek.pg.connection.support.PgConnectionMocks.connectionTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@Tag("fast")
class HighAvailabilityPgConnectionImplTest {

    private final PgConnection primary = connectionTo("jdbc:postgresql://primary:5432", true);
    private final PgConnection replica = connectionTo("jdbc:postgresql://replica:5432", false);

    @Test
    void ofPrimary() {
        try (HighAvailabilityPgConnection haPgConnection = HighAvailabilityPgConnectionImpl.of(primary)) {
            assertThat(haPgConnection).isNotNull();
            assertThat(haPgConnection.getConnectionsToAllHostsInCluster())
                .isNotNull()
                .hasSize(1)
                .containsExactly(primary)
                .isUnmodifiable();
            assertThat(haPgConnection.getConnectionsToAllHostsInCluster().iterator().next())
                .isEqualTo(haPgConnection.getConnectionToPrimary());
        }
    }

    @Test
    void shouldBeUnmodifiable() {
        try (HighAvailabilityPgConnection haPgConnection = HighAvailabilityPgConnectionImpl.of(primary)) {
            assertThat(haPgConnection).isNotNull();
            assertThat(haPgConnection.getConnectionsToAllHostsInCluster())
                .isNotNull()
                .hasSize(1)
                .containsExactly(primary)
                .isUnmodifiable();
        }
    }

    @Test
    void withReplicas() {
        try (LogsCaptor ignored = new LogsCaptor(HighAvailabilityPgConnectionImpl.class, Level.FINEST)) {
            try (HighAvailabilityPgConnection haPgConnection = HighAvailabilityPgConnectionImpl.of(primary, List.of(primary, replica), 5L)) {
                assertThat(haPgConnection)
                    .isNotNull();
                Awaitility
                    .await()
                    .atMost(Duration.ofSeconds(2L))
                    .pollDelay(Duration.ofMillis(20L))
                    .until(() -> Boolean.TRUE);
                assertThat(haPgConnection.getConnectionsToAllHostsInCluster())
                    .isNotNull()
                    .hasSize(2)
                    .containsExactlyInAnyOrder(primary, replica)
                    .isUnmodifiable();
                assertThat(haPgConnection.getConnectionToPrimary())
                    .isSameAs(primary);
                assertThat(Thread.getAllStackTraces().keySet())
                    .filteredOn(thread -> "pg-index-health-primary-updater".equals(thread.getName()))
                    .isNotEmpty()
                    .allMatch(Thread::isDaemon);
            }
        }
    }

    @Test
    void shouldContainsConnectionToPrimary() {
        final List<PgConnection> connectionsOnlyToReplicas = List.of(replica);
        assertThatThrownBy(() -> HighAvailabilityPgConnectionImpl.of(primary, connectionsOnlyToReplicas))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("connectionsToAllHostsInCluster have to contain a connection to the primary");
    }

    @Test
    void closeShouldCloseConnectionsToAllHostsEvenIfSomeOfThemFail() {
        // The order of the hosts is not defined, so both of them fail
        doThrow(new IllegalStateException("primary")).when(primary).close();
        doThrow(new IllegalStateException("replica")).when(replica).close();
        try (LogsCaptor logsCaptor = new LogsCaptor(HighAvailabilityPgConnectionImpl.class, Level.WARNING)) {
            HighAvailabilityPgConnectionImpl.of(primary, List.of(primary, replica)).close();

            verify(primary).close();
            verify(replica).close();
            assertThat(logsCaptor.getLogs())
                .extracting(LogRecord::getMessage)
                .containsExactlyInAnyOrder(
                    "Cannot close the connection to host " + primary.getHost(),
                    "Cannot close the connection to host " + replica.getHost());
        }
    }
}
