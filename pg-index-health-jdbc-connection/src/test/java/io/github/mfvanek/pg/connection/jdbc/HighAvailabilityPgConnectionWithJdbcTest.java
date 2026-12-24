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

import io.github.mfvanek.pg.connection.HighAvailabilityPgConnection;
import io.github.mfvanek.pg.connection.HighAvailabilityPgConnectionImpl;
import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.PrimaryHostDeterminerImpl;
import io.github.mfvanek.pg.connection.factory.HighAvailabilityPgConnectionFactoryImpl;
import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import io.github.mfvanek.pg.connection.host.HostAware;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.jdbc.factory.JdbcPgConnectionFactory;
import io.github.mfvanek.pg.connection.jdbc.support.DatabaseAwareTestBase;
import io.github.mfvanek.pg.connection.query.SqlQuery;
import org.apache.commons.dbcp2.BasicDataSource;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class HighAvailabilityPgConnectionWithJdbcTest extends DatabaseAwareTestBase {

    @Test
    void withReplicas() {
        try (LogsCaptor ignored = new LogsCaptor(HighAvailabilityPgConnectionImpl.class, Level.FINEST)) {
            final PgConnection primary = getJdbcPgConnection();
            final PgConnection replica = JdbcPgConnection.of(getDataSource(), PgHostImpl.ofUrl("jdbc:postgresql://replica:5432"));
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
            }
        }
    }

    @Test
    void closeShouldCloseOnlyPoolsCreatedByFactory() {
        final String url = getUrl() + (getUrl().contains("?") ? "&" : "?") + "ApplicationName=closed_with_ha_connection";
        final SqlQuery query = SqlQuery.of("select count(*) as sessions from pg_stat_activity where application_name = 'closed_with_ha_connection'");
        final PgConnection connectionWithOwnDataSource = getJdbcPgConnection();
        try (HighAvailabilityPgConnection ignored = new HighAvailabilityPgConnectionFactoryImpl(new JdbcPgConnectionFactory(), new PrimaryHostDeterminerImpl())
            .ofUrl(url, getUserName(), getPassword())) {
            assertThat(connectionWithOwnDataSource.executeQuery(query, row -> row.getLong("sessions")))
                .containsExactly(1L);
        }
        // The data source of the user stays open
        connectionWithOwnDataSource.close();
        Awaitility
            .await()
            .atMost(Duration.ofSeconds(5L))
            .untilAsserted(() -> assertThat(connectionWithOwnDataSource.executeQuery(query, row -> row.getLong("sessions")))
                .containsExactly(0L));
    }

    @Test
    void closeShouldCloseAllGivenConnectionsToTheSameHost() throws SQLException {
        final BasicDataSource primaryPool = mock(BasicDataSource.class);
        final BasicDataSource firstPool = mock(BasicDataSource.class);
        final BasicDataSource secondPool = mock(BasicDataSource.class);
        HighAvailabilityPgConnectionImpl.of(JdbcPgConnection.ofOwned(primaryPool, getHost()),
            List.of(JdbcPgConnection.ofOwned(firstPool, getHost()), JdbcPgConnection.ofOwned(secondPool, getHost()))).close();

        verify(primaryPool).close();
        verify(firstPool).close();
        verify(secondPool).close();
    }

    @Test
    void shouldSkipHostThatDoesNotAnswer() throws IOException {
        // Connections are accepted by the operating system, but nobody reads from them. An IP address goes before "localhost" in alphabetical order
        try (ServerSocket silentHost = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            final String silentHostUrl = "jdbc:postgresql://" + silentHost.getInetAddress().getHostAddress() + ':' + silentHost.getLocalPort() +
                "/postgres?sslmode=disable&loginTimeout=1";
            try (HighAvailabilityPgConnection haPgConnection = new HighAvailabilityPgConnectionFactoryImpl(new JdbcPgConnectionFactory(), new PrimaryHostDeterminerImpl())
                .ofUrls(List.of(silentHostUrl, getUrl()), getUserName(), getPassword())) {
                assertThat(haPgConnection.getConnectionToPrimary().getHost())
                    .isEqualTo(getHost());
                assertThat(haPgConnection.getConnectionsToAllHostsInCluster())
                    .extracting(HostAware::getHost)
                    .containsExactlyInAnyOrder(PgHostImpl.ofUrl(silentHostUrl), getHost());
            }
        }
    }
}
