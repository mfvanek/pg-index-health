/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.r2dbc;

import io.github.mfvanek.pg.connection.HighAvailabilityPgConnection;
import io.github.mfvanek.pg.connection.PrimaryHostDeterminerImpl;
import io.github.mfvanek.pg.connection.PrimaryHostFinder;
import io.github.mfvanek.pg.connection.factory.HighAvailabilityPgConnectionFactoryImpl;
import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import io.github.mfvanek.pg.connection.host.HostAware;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.r2dbc.factory.R2dbcPgConnectionFactory;
import io.github.mfvanek.pg.testing.PostgreSqlClusterWrapper;
import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.junit.jupiter.api.Test;

import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;

class R2dbcPgConnectionOnClusterTest {

    @Test
    void primaryHostShouldBeFoundAmongMultipleHosts() {
        try (LogsCaptor logsCaptor = new LogsCaptor(PrimaryHostFinder.class, Level.WARNING);
             PostgreSqlClusterWrapper cluster = PostgreSqlClusterWrapper.builder().build()) {
            final String commonUrl = cluster.getCommonR2dbcUrlToPrimary();
            final String userName = cluster.getUsername();
            final String password = cluster.getPassword();
            final PgHost primaryHost = PgHostImpl.ofUrl(cluster.getFirstContainerR2dbcUrl());
            final ConnectionFactory connectionFactory = connectionFactoryFor(commonUrl, userName, password);
            assertThat(R2dbcPgConnection.ofUrl(connectionFactory, commonUrl, userName, password).getHost())
                .isEqualTo(primaryHost);

            final String commonUrlWithPool = commonUrl.replace("r2dbc:", "r2dbc:pool:");
            assertThat(R2dbcPgConnection.ofUrl(connectionFactory, commonUrlWithPool, userName, password).getHost())
                .as("a connection pool in the URL")
                .isEqualTo(primaryHost);

            final ConnectionFactory connectionFactoryToStandBy = connectionFactoryFor(cluster.getSecondContainerR2dbcUrl(), userName, password);
            assertThat(R2dbcPgConnection.ofUrl(connectionFactoryToStandBy, commonUrl, userName, password).getHost())
                .isEqualTo(primaryHost);
            assertThat(logsCaptor.getLogs())
                .as("the replica is available, so it is skipped without a warning")
                .isEmpty();

            try (HighAvailabilityPgConnection haPgConnection = new HighAvailabilityPgConnectionFactoryImpl(new R2dbcPgConnectionFactory(), new PrimaryHostDeterminerImpl())
                .ofUrl(commonUrlWithPool, userName, password)) {
                assertThat(haPgConnection.getConnectionsToAllHostsInCluster())
                    .extracting(HostAware::getHost)
                    .containsExactlyInAnyOrder(primaryHost, PgHostImpl.ofUrl(cluster.getSecondContainerR2dbcUrl()));
                assertThat(haPgConnection.getConnectionToPrimary().getHost())
                    .isEqualTo(primaryHost);
            }
        }
    }

    private static ConnectionFactory connectionFactoryFor(final String pgUrl, final String userName, final String password) {
        return ConnectionFactories.get(ConnectionFactoryOptions.parse(pgUrl)
            .mutate()
            .option(ConnectionFactoryOptions.USER, userName)
            .option(ConnectionFactoryOptions.PASSWORD, password)
            .build());
    }
}
