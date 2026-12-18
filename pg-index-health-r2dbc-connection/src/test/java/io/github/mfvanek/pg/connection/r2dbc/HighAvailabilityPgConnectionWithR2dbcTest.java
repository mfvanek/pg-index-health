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
import io.github.mfvanek.pg.connection.factory.HighAvailabilityPgConnectionFactory;
import io.github.mfvanek.pg.connection.factory.HighAvailabilityPgConnectionFactoryImpl;
import io.github.mfvanek.pg.connection.host.HostAware;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.r2dbc.factory.R2dbcPgConnectionFactory;
import io.github.mfvanek.pg.testing.PostgreSqlClusterWrapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HighAvailabilityPgConnectionWithR2dbcTest {

    private final HighAvailabilityPgConnectionFactory haPgConnectionFactory =
        new HighAvailabilityPgConnectionFactoryImpl(new R2dbcPgConnectionFactory(), new PrimaryHostDeterminerImpl());

    @Test
    void shouldFindPrimaryByFailoverUrlWithConnectionPool() {
        try (PostgreSqlClusterWrapper cluster = PostgreSqlClusterWrapper.builder().build();
             HighAvailabilityPgConnection haPgConnection = haPgConnectionFactory.ofUrl(
                 cluster.getCommonR2dbcUrlToPrimary().replace("r2dbc:", "r2dbc:pool:"), cluster.getUsername(), cluster.getPassword())) {
            assertThat(haPgConnection.getConnectionsToAllHostsInCluster())
                .extracting(HostAware::getHost)
                .containsExactlyInAnyOrder(
                    PgHostImpl.ofUrl(cluster.getFirstContainerR2dbcUrl()),
                    PgHostImpl.ofUrl(cluster.getSecondContainerR2dbcUrl()));
            assertThat(haPgConnection.getConnectionToPrimary().getHost())
                .isEqualTo(PgHostImpl.ofUrl(cluster.getFirstContainerR2dbcUrl()));
        }
    }
}
