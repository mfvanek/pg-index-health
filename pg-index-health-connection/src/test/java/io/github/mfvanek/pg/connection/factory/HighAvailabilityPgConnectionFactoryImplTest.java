/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.factory;

import io.github.mfvanek.pg.connection.HighAvailabilityPgConnection;
import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.PrimaryHostDeterminer;
import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.LogRecord;

import static io.github.mfvanek.pg.connection.support.PgConnectionMocks.connectionTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("fast")
class HighAvailabilityPgConnectionFactoryImplTest {

    private final PrimaryHostDeterminer primaryHostDeterminer = mock(PrimaryHostDeterminer.class);
    private final HighAvailabilityPgConnectionFactory connectionFactory =
        new HighAvailabilityPgConnectionFactoryImpl((pgUrl, userName, password) -> connectionTo(pgUrl), primaryHostDeterminer);

    @Test
    void onlyWriteUrl() {
        doAnswer(invocation -> {
            final PgConnection connection = invocation.getArgument(0, PgConnection.class);
            return "host-1".equals(connection.getHost().getName());
        }).when(primaryHostDeterminer).isPrimary(any(PgConnection.class));
        try (HighAvailabilityPgConnection haPgConnection = connectionFactory.ofUrl(
            "jdbc:postgresql://host-1:6432,host-2:6432/db_name?ssl=true&sslmode=require", "postgres", "postgres")) {
            assertThat(haPgConnection)
                .isNotNull()
                .satisfies(c -> assertThat(c.getConnectionsToAllHostsInCluster())
                    .hasSize(2)
                    .isUnmodifiable());
            checkPrimary(haPgConnection);
        }
    }

    @Test
    void writeAndReadUrl() {
        doAnswer(invocation -> {
            final PgConnection connection = invocation.getArgument(0, PgConnection.class);
            return "host-2".equals(connection.getHost().getName());
        }).when(primaryHostDeterminer).isPrimary(any(PgConnection.class));
        try (HighAvailabilityPgConnection haPgConnection = connectionFactory.ofUrls(
            List.of("jdbc:postgresql://host-1:6432,host-2:6432/db_name?ssl=true&sslmode=require",
                "jdbc:postgresql://host-2:6432,host-3:6432,host-4:6432/db_name?ssl=true&sslmode=require"),
            "postgres", "postgres")) {
            assertThat(haPgConnection)
                .isNotNull()
                .satisfies(c -> assertThat(c.getConnectionsToAllHostsInCluster())
                    .hasSize(4)
                    .isUnmodifiable());
            checkPrimary(haPgConnection);
        }
    }

    @Test
    void writeAndReadR2dbcUrls() {
        doAnswer(invocation -> {
            final PgConnection connection = invocation.getArgument(0, PgConnection.class);
            return "host-2".equals(connection.getHost().getName());
        }).when(primaryHostDeterminer).isPrimary(any(PgConnection.class));
        try (HighAvailabilityPgConnection haPgConnection = connectionFactory.ofUrls(
            List.of("r2dbc:postgresql:failover://user:password@host-1:6432,host-2/db_name?targetServerType=primary",
                "r2dbc:postgresql://host-2:5432/db_name", "r2dbc:pool:postgresql://host-3/db_name"),
            "postgres", "postgres")) {
            assertThat(haPgConnection.getConnectionsToAllHostsInCluster())
                .extracting(c -> c.getHost().getPgUrl())
                .containsExactlyInAnyOrder(
                    "r2dbc:postgresql://user:password@host-1:6432/db_name?targetServerType=any",
                    "r2dbc:postgresql://host-2:5432/db_name",
                    "r2dbc:postgresql://host-3:5432/db_name");
            checkPrimary(haPgConnection);
        }
    }

    @Test
    void asyncReplica() {
        doAnswer(invocation -> {
            final PgConnection connection = invocation.getArgument(0, PgConnection.class);
            return "host-2".equals(connection.getHost().getName());
        }).when(primaryHostDeterminer).isPrimary(any(PgConnection.class));
        final ConnectionCredentials credentials = ConnectionCredentials.of(List.of(
            "jdbc:postgresql://host-1:6432,host-2:6432/db_name?ssl=true&sslmode=require",
            "jdbc:postgresql://host-2:6432,host-3:6432,host-4:6432/db_name?ssl=true&sslmode=require",
            "jdbc:postgresql://host-5:6432/db_name?ssl=true&sslmode=require"), "postgres", "postgres");
        try (HighAvailabilityPgConnection haPgConnection = connectionFactory.of(credentials)) {
            assertThat(haPgConnection)
                .isNotNull()
                .satisfies(c -> assertThat(c.getConnectionsToAllHostsInCluster())
                    .hasSize(5)
                    .isUnmodifiable());
            checkPrimary(haPgConnection);
        }
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void withInvalidArguments() {
        assertThatThrownBy(() -> connectionFactory.of(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("credentials cannot be null");

        assertThatThrownBy(() -> connectionFactory.ofUrl(null, null, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("writeUrl cannot be null");
        assertThatThrownBy(() -> connectionFactory.ofUrl("jdbc:postgresql://host-1:6432/db_name", null, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("userName cannot be null");
        assertThatThrownBy(() -> connectionFactory.ofUrl("jdbc:postgresql://host-1:6432/db_name", "u", null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("password cannot be null");

        assertThatThrownBy(() -> connectionFactory.ofUrls(null, null, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("connectionUrls cannot be null");
        final Set<String> urls = Set.of("jdbc:postgresql://host-1:6432/db_name");
        assertThatThrownBy(() -> connectionFactory.ofUrls(urls, null, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("userName cannot be null");
        assertThatThrownBy(() -> connectionFactory.ofUrls(urls, "u", null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("password cannot be null");
    }

    @Test
    void shouldFailWhenPrimaryHosNotFound() {
        when(primaryHostDeterminer.isPrimary(any(PgConnection.class))).thenReturn(Boolean.FALSE);
        assertThatThrownBy(() -> connectionFactory.ofUrl("jdbc:postgresql://host-1:6432,host-2:6432/db_name", "postgres", "postgres"))
            .isInstanceOf(NoSuchElementException.class)
            .hasMessageStartingWith("Connection to primary host not found in ")
            .satisfies(e -> assertThat(e.getSuppressed()).isEmpty());

        when(primaryHostDeterminer.isPrimary(any(PgConnection.class)))
            .thenThrow(new IllegalStateException("host-1 is unreachable"), new IllegalStateException("host-2 is unreachable"));
        assertThatThrownBy(() -> connectionFactory.ofUrl("jdbc:postgresql://host-1:6432,host-2:6432/db_name", "postgres", "postgres"))
            .isInstanceOf(NoSuchElementException.class)
            .hasMessageStartingWith("Connection to primary host not found in ")
            .satisfies(e -> assertThat(e.getSuppressed())
                .extracting(Throwable::getMessage)
                .containsExactly("host-1 is unreachable", "host-2 is unreachable"));
    }

    @Test
    void shouldCloseCreatedConnectionsOnError() {
        final List<PgConnection> createdConnections = new ArrayList<>();
        final HighAvailabilityPgConnectionFactory failingFactory = new HighAvailabilityPgConnectionFactoryImpl((pgUrl, userName, password) -> {
            if (pgUrl.contains("host-3")) {
                throw new IllegalStateException("cannot create a connection to host-3");
            }
            final PgConnection connection = connectionTo(pgUrl);
            doAnswer(i -> {
                throw new IllegalStateException("cannot close " + connection.getHost().getName());
            }).when(connection).close();
            createdConnections.add(connection);
            return connection;
        }, primaryHostDeterminer);
        assertThatThrownBy(() -> failingFactory.ofUrl("jdbc:postgresql://host-1:6432,host-2:6432,host-3:6432/db_name", "postgres", "postgres"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("cannot create a connection to host-3")
            .satisfies(e -> assertThat(e.getSuppressed())
                .extracting(Throwable::getMessage)
                .containsExactly("cannot close host-1", "cannot close host-2"));
        assertThat(createdConnections)
            .hasSize(2)
            .allSatisfy(c -> verify(c).close());
    }

    @Test
    void shouldSkipFailedHostWhileLookingForPrimary() {
        when(primaryHostDeterminer.isPrimary(any(PgConnection.class)))
            .thenThrow(new IllegalStateException("host-1 is unreachable"))
            .thenReturn(Boolean.TRUE);
        try (LogsCaptor logsCaptor = new LogsCaptor(HighAvailabilityPgConnectionFactoryImpl.class, Level.WARNING);
             HighAvailabilityPgConnection haPgConnection = connectionFactory.ofUrl("jdbc:postgresql://host-1:6432,host-2:6432/db_name", "postgres", "postgres")) {
            assertThat(haPgConnection.getConnectionToPrimary().getHost().getName())
                .isEqualTo("host-2");
            assertThat(haPgConnection.getConnectionsToAllHostsInCluster())
                .extracting(c -> c.getHost().getName())
                .containsExactlyInAnyOrder("host-1", "host-2");
            assertThat(logsCaptor.getLogs())
                .extracting(LogRecord::getMessage)
                .containsExactly("Host host-1:6432 is skipped while looking for the primary: its role cannot be determined");
        }
    }

    @Test
    void shouldNotFailWhenSplitBrainOrMultiMasterConfiguration() {
        when(primaryHostDeterminer.isPrimary(any(PgConnection.class))).thenReturn(Boolean.TRUE);
        try (HighAvailabilityPgConnection haPgConnection = connectionFactory.ofUrl(
            "jdbc:postgresql://host-D:6432,host-A:6432/db_name", "postgres", "postgres")) {
            assertThat(haPgConnection)
                .isNotNull()
                .satisfies(c -> assertThat(c.getConnectionsToAllHostsInCluster())
                    .hasSize(2)
                    .isUnmodifiable());
            assertThat(haPgConnection.getConnectionToPrimary())
                .isNotNull()
                .satisfies(c -> assertThat(c.getHost().getName()).isEqualTo("host-A"));
        }
    }

    @SuppressWarnings("DirectInvocationOnMock")
    private void checkPrimary(final HighAvailabilityPgConnection haPgConnection) {
        assertThat(haPgConnection.getConnectionToPrimary())
            .isNotNull()
            .satisfies(c -> verify(primaryHostDeterminer).isPrimary(c));
        for (final PgConnection connection : haPgConnection.getConnectionsToAllHostsInCluster()) {
            if (primaryHostDeterminer.isPrimary(connection)) {
                assertThat(connection).isSameAs(haPgConnection.getConnectionToPrimary());
            }
        }
    }
}
