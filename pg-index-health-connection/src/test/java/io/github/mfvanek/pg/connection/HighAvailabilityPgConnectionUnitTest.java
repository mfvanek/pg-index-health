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
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import org.awaitility.Awaitility;
import org.awaitility.core.ConditionFactory;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.stubbing.Answer;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.LogRecord;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Tag("fast")
class HighAvailabilityPgConnectionUnitTest {

    private final ConnectionMocks firstConnectionMocks = new ConnectionMocks();
    private final ConnectionMocks secondConnectionMocks = new ConnectionMocks();

    @Test
    void cachedPrimaryWillBeReturnedIfThereIsNoPrimaryUpdate() {
        initMocks(firstConnectionMocks, true);
        initMocks(secondConnectionMocks, false);

        final List<PgConnection> pgConnections = prepareConnections();
        try (HighAvailabilityPgConnection haPgConnection = HighAvailabilityPgConnectionImpl.of(pgConnections.get(0), pgConnections, 10L)) {
            assertThat(haPgConnection.getConnectionToPrimary())
                .as("First connection is primary")
                .isEqualTo(pgConnections.get(0))
                .as("Second connection is not primary")
                .isNotEqualTo(pgConnections.get(1));
            waitForSeveralChecksOfPrimary();

            firstConnectionMocks.primary.set(false);
            waitForSeveralChecksOfPrimary();
            assertThat(haPgConnection.getConnectionToPrimary())
                .as("Without new primary first connection considered as primary")
                .isEqualTo(pgConnections.get(0));

            secondConnectionMocks.primary.set(true);
            await()
                .untilAsserted(() -> assertThat(haPgConnection.getConnectionToPrimary())
                    .as("Second connection become new primary")
                    .isEqualTo(pgConnections.get(1)));
        }
    }

    @Test
    void updateConnectionToPrimaryShouldCatchAndLogExceptions() {
        try (LogsCaptor logsCaptor = new LogsCaptor(HighAvailabilityPgConnectionImpl.class, Level.WARNING)) {
            initMocksWithException(firstConnectionMocks);
            initMocksWithException(secondConnectionMocks);

            final List<PgConnection> pgConnections = prepareConnections();
            try (HighAvailabilityPgConnection ignored = HighAvailabilityPgConnectionImpl.of(pgConnections.get(0), pgConnections, 10L)) {
                await()
                    .untilAsserted(() -> assertThat(logsCaptor.getLogs())
                        .hasSizeGreaterThanOrEqualTo(10)
                        .allMatch(l -> l.getMessage().contains("Exception during primary detection for host")));
            }
        }
    }

    @Test
    void updateConnectionToPrimaryShouldLogHostWithMaskedCredentials() {
        try (LogsCaptor logsCaptor = new LogsCaptor(HighAvailabilityPgConnectionImpl.class, Level.FINE)) {
            initMocks(firstConnectionMocks, true);
            initMocks(secondConnectionMocks, false);
            when(firstConnectionMocks.pgConnection.getHost())
                .thenReturn(PgHostImpl.ofUrl("r2dbc:postgresql://user:secret@localhost-1:5432/db"));
            when(secondConnectionMocks.pgConnection.getHost())
                .thenReturn(PgHostImpl.ofUrl("r2dbc:postgresql://user:secret@localhost-2:5432/db"));

            final List<PgConnection> pgConnections = List.of(firstConnectionMocks.pgConnection, secondConnectionMocks.pgConnection);
            try (HighAvailabilityPgConnection ignored = HighAvailabilityPgConnectionImpl.of(pgConnections.get(0), pgConnections, 10L)) {
                await()
                    .until(() -> !logsCaptor.getLogs().isEmpty());

                assertThat(logsCaptor.getLogs())
                    .extracting(LogRecord::getMessage)
                    .containsOnly("Current primary is PgHostImpl{pgUrl='r2dbc:postgresql://*****@localhost-1:5432/db', " +
                        "hostName=localhost-1, port=5432, maybePrimary=true}");
            }
        }
    }

    @Test
    void closeShouldStopCheckOfPrimaryWithoutWarnings() {
        final AtomicInteger queriesCount = new AtomicInteger();
        final CompletableFuture<Thread> updaterThread = new CompletableFuture<>();
        // The hosts are checked in any order: the query to the first of them waits until close() interrupts it
        final Answer<List<Object>> endlessQuery = invocation -> {
            queriesCount.incrementAndGet();
            updaterThread.complete(Thread.currentThread());
            new CountDownLatch(1).await();
            return List.of();
        };
        when(firstConnectionMocks.pgConnection.executeQuery(any(), any(), any(), any())).thenAnswer(endlessQuery);
        when(secondConnectionMocks.pgConnection.executeQuery(any(), any(), any(), any())).thenAnswer(endlessQuery);

        final List<PgConnection> pgConnections = prepareConnections();
        try (LogsCaptor logsCaptor = new LogsCaptor(HighAvailabilityPgConnectionImpl.class, Level.WARNING)) {
            try (HighAvailabilityPgConnection ignored = HighAvailabilityPgConnectionImpl.of(pgConnections.get(0), pgConnections, 10L)) {
                updaterThread.join();
            }
            await()
                .until(() -> !updaterThread.join().isAlive());

            assertThat(queriesCount)
                .hasValue(1);
            assertThat(logsCaptor.getLogs())
                .isEmpty();
        }
    }

    // the time of a check is OS dependent, so its result is awaited instead of a fixed delay
    private static ConditionFactory await() {
        return Awaitility
            .await()
            .atMost(Duration.ofSeconds(10L))
            .pollInterval(Duration.ofMillis(10L));
    }

    private void waitForSeveralChecksOfPrimary() {
        final int firstChecks = firstConnectionMocks.checksCount.get();
        final int secondChecks = secondConnectionMocks.checksCount.get();
        await()
            .until(() -> firstConnectionMocks.checksCount.get() >= firstChecks + 3 && secondConnectionMocks.checksCount.get() >= secondChecks + 3);
    }

    private static void initMocks(final ConnectionMocks connectionMocks, final boolean primary) {
        connectionMocks.primary.set(primary);
        when(connectionMocks.pgConnection.executeQuery(any(), any(), any(), any()))
            .thenAnswer(invocation -> {
                connectionMocks.checksCount.incrementAndGet();
                return List.of(connectionMocks.primary.get());
            });
    }

    private static void initMocksWithException(final ConnectionMocks connectionMocks) {
        when(connectionMocks.pgConnection.executeQuery(any(), any(), any(), any()))
            .thenThrow(RuntimeException.class);
    }

    private List<PgConnection> prepareConnections() {
        when(firstConnectionMocks.pgConnection.getHost())
            .thenReturn(PgHostImpl.ofUrl("jdbc:postgresql://localhost-1:5432"));
        when(secondConnectionMocks.pgConnection.getHost())
            .thenReturn(PgHostImpl.ofUrl("jdbc:postgresql://localhost-2:5432"));
        return List.of(firstConnectionMocks.pgConnection, secondConnectionMocks.pgConnection);
    }

    private static final class ConnectionMocks {

        private final PgConnection pgConnection = mock(PgConnection.class);
        private final AtomicBoolean primary = new AtomicBoolean();
        private final AtomicInteger checksCount = new AtomicInteger();
    }
}
