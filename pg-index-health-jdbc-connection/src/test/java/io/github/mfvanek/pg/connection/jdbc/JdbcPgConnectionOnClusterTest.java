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

import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.testing.PostgreSqlClusterWrapper;
import org.apache.commons.dbcp2.BasicDataSource;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JdbcPgConnectionOnClusterTest {

    @Test
    void ofUrlShouldFindPrimaryHostAmongMultipleHosts() throws SQLException {
        try (PostgreSqlClusterWrapper cluster = PostgreSqlClusterWrapper.builder().build();
             BasicDataSource dataSourceWithMultipleHosts = new BasicDataSource()) {
            final String commonUrl = cluster.getCommonUrlToPrimary();
            final PgHost primaryHost = PgHostImpl.ofUrl(cluster.getFirstContainerJdbcUrl());
            assertThat(JdbcPgConnection.ofUrl(cluster.getDataSourceForPrimary(), commonUrl, cluster.getUsername(), cluster.getPassword()).getHost())
                .isEqualTo(primaryHost);

            dataSourceWithMultipleHosts.setUrl(commonUrl);
            dataSourceWithMultipleHosts.setUsername(cluster.getUsername());
            dataSourceWithMultipleHosts.setPassword(cluster.getPassword());
            assertThat(JdbcPgConnection.ofUrl(dataSourceWithMultipleHosts, null, cluster.getUsername(), cluster.getPassword()).getHost())
                .as("the URL from the connection metadata contains all hosts of the data source")
                .isEqualTo(primaryHost);

            assertThatThrownBy(() -> JdbcPgConnection.ofUrl(cluster.getDataSourceForStandBy(), commonUrl, cluster.getUsername(), cluster.getPassword()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("pgConnection does not connect to the primary host " + primaryHost.getName() + ':' + primaryHost.getPort());
        }
    }
}
