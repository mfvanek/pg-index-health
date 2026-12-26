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

import io.github.mfvanek.pg.connection.PrimaryHostFinder;
import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.jdbc.factory.PgConnectionHelper;
import io.github.mfvanek.pg.testing.PostgreSqlClusterWrapper;
import org.apache.commons.dbcp2.BasicDataSource;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;

class JdbcPgConnectionOnClusterTest {

    @Test
    void ofUrlShouldFindPrimaryHostAmongMultipleHosts() throws SQLException {
        try (LogsCaptor logsCaptor = new LogsCaptor(PrimaryHostFinder.class, Level.WARNING);
             PostgreSqlClusterWrapper cluster = PostgreSqlClusterWrapper.builder().build()) {
            final String commonUrl = cluster.getCommonUrlToPrimary();
            final PgHost primaryHost = PgHostImpl.ofUrl(cluster.getFirstContainerJdbcUrl());
            assertThat(JdbcPgConnection.ofUrl(cluster.getDataSourceForPrimary(), commonUrl, cluster.getUsername(), cluster.getPassword()).getHost())
                .isEqualTo(primaryHost);

            try (BasicDataSource dataSourceWithMultipleHosts = PgConnectionHelper.createDataSource(cluster.getCommonUrlToPrimary(), cluster.getUsername(), cluster.getPassword())) {
                assertThat(JdbcPgConnection.ofUrl(dataSourceWithMultipleHosts, null, cluster.getUsername(), cluster.getPassword()).getHost())
                    .as("the URL from the connection metadata contains all hosts of the data source")
                    .isEqualTo(primaryHost);
            }

            assertThat(JdbcPgConnection.ofUrl(cluster.getDataSourceForStandBy(), commonUrl, cluster.getUsername(), cluster.getPassword()).getHost())
                .isEqualTo(primaryHost);

            assertThat(logsCaptor.getLogs())
                .as("the replica is available, so it is skipped without a warning")
                .isEmpty();
        }
    }
}
