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
import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.jdbc.support.DatabaseAwareTestBase;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;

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
}
