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

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.jdbc.support.DatabaseAwareTestBase;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.connection.query.SqlQuery;
import nl.jqno.equalsverifier.EqualsVerifier;
import org.apache.commons.dbcp2.BasicDataSource;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class JdbcPgConnectionTest extends DatabaseAwareTestBase {

    @Test
    void getHostShouldReturnHostOfConnection() {
        final PgConnection connection = getJdbcPgConnection();
        assertThat(connection.getHost())
            .isEqualTo(getHost());
    }

    @Test
    void isPrimaryForAnyHost() {
        final int port = getPort();
        final String readUrl = String.format(Locale.ROOT, """
            jdbc:postgresql://localhost:%d/postgres?\
            prepareThreshold=0&preparedStatementCacheQueries=0&targetServerType=preferSecondary""", port);
        final PgConnection any = JdbcPgConnection.of(getDataSource(), PgHostImpl.ofUrl(readUrl));
        assertThat(any).isNotNull();
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void withInvalidArguments() {
        assertThatThrownBy(() -> JdbcPgConnection.of(null, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("dataSource cannot be null");

        final DataSource dataSource = getDataSource();
        assertThatThrownBy(() -> JdbcPgConnection.of(dataSource, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("host cannot be null");

        assertThatThrownBy(() -> JdbcPgConnection.ofUrl(null, null, null, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("dataSource cannot be null");

        assertThatThrownBy(() -> JdbcPgConnection.ofUrl(dataSource, "r2dbc:postgresql://localhost:5432/postgres", null, null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
    }

    @Test
    void executeQueryShouldBindNamedParametersByOccurrence() {
        final SqlQuery query = SqlQuery.of("""
            select :name::text as name, :count::bigint as count, :name::text || '_' || g::text as label
            from generate_series(1, :count::int) g
            order by g""");
        final Map<String, Object> parameters = Map.of("name", "row", "count", 3L, "unused", "ignored");
        try (LogsCaptor logsCaptor = new LogsCaptor(JdbcPgConnection.class, Level.FINEST)) {
            final List<String> result = getJdbcPgConnection().executeQuery(query, parameters,
                row -> row.getString("label") + ':' + row.getString("name") + ':' + row.getLong("count"));
            assertThat(result)
                .containsExactly("row_1:row:3", "row_2:row:3", "row_3:row:3");
            assertThat(logsCaptor.getLogs())
                .extracting(LogRecord::getMessage)
                .satisfiesExactly(
                    m -> assertThat(m).contains("with parameters [row, 3, row, 3]").contains("from generate_series(1, ?::int) g"),
                    m -> assertThat(m).isEqualTo("Query completed with result [row_1:row:3, row_2:row:3, row_3:row:3]"));
        }
    }

    @Test
    void executeQueryWithoutParametersShouldWork() {
        final List<Boolean> result = getJdbcPgConnection().executeQuery(SqlQuery.of("select true as flag"), row -> row.getBoolean("flag"));
        assertThat(result)
            .containsExactly(Boolean.TRUE);

        final List<Long> empty = getJdbcPgConnection().executeQuery(SqlQuery.of("select 1::bigint as n where false"), row -> row.getLong("n"));
        assertThat(empty)
            .isEmpty();
    }

    @Test
    void executeInvalidQueryShouldThrowPgSqlException() {
        final PgConnection connection = getJdbcPgConnection();
        final SqlQuery query = SqlQuery.of("select unknown_field from unknown_table where schema = :schema_name_param::text");
        final Map<String, Object> parameters = Map.of("schema_name_param", "s");
        final DbRowExtractor<String> extractor = row -> row.getString("unknown_field");
        assertThatThrownBy(() -> connection.executeQuery(query, parameters, extractor))
            .isInstanceOf(PgSqlException.class)
            .hasCauseInstanceOf(SQLException.class)
            .hasMessageContaining("unknown_table")
            .hasFieldOrPropertyWithValue("sqlState", "42P01");
    }

    @Test
    void executeQueryShouldFailOnTimeout() throws SQLException {
        final SqlQuery query = SqlQuery.of("select pg_sleep(5)::text as s");
        final DbRowExtractor<String> extractor = row -> row.getString("s");
        final PgConnection connection = getJdbcPgConnection();
        final Map<String, Object> parameters = Map.of();
        final Duration queryTimeout = Duration.ofMillis(100L);
        assertThatThrownBy(() -> connection.executeQuery(query, parameters, extractor, queryTimeout))
            .isInstanceOf(PgSqlException.class)
            .hasFieldOrPropertyWithValue("sqlState", "57014");

        try (Connection connectionFromPool = getDataSource().getConnection()) {
            assertThat(connectionFromPool.getNetworkTimeout())
                .as("the pool does not reset the network timeout itself")
                .isZero();
        }
    }

    @Test
    void executeQueryShouldFailWhenParameterIsNotSpecified() {
        final DataSource dataSourceMock = mock(DataSource.class);
        final PgConnection connection = JdbcPgConnection.of(dataSourceMock, getHost());
        final SqlQuery query = SqlQuery.of("select :schema_name_param::text as s");
        final Map<String, Object> parameters = Map.of();
        final DbRowExtractor<String> extractor = row -> row.getString("s");
        assertThatThrownBy(() -> connection.executeQuery(query, parameters, extractor))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Parameter 'schema_name_param' is not specified");
        verifyNoInteractions(dataSourceMock);
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void executeQueryWithInvalidArguments() {
        final PgConnection connection = getJdbcPgConnection();
        final SqlQuery query = SqlQuery.of("select 1");
        final DbRowExtractor<String> extractor = row -> "";
        assertThatThrownBy(() -> connection.executeQuery(null, Map.of(), extractor))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("query cannot be null");
        assertThatThrownBy(() -> connection.executeQuery(query, null, extractor))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("parameters cannot be null");
        assertThatThrownBy(() -> connection.executeQuery(query, Map.of(), null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("extractor cannot be null");
        assertThatThrownBy(() -> connection.executeQuery(query, Map.of(), extractor, Duration.ZERO))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("timeout must be positive");
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void equalsAndHashCode() {
        final PgHost host = PgHostImpl.ofUrl("jdbc:postgresql://first:6432");
        final PgConnection first = JdbcPgConnection.of(getDataSource(), host);
        final PgConnection theSame = JdbcPgConnection.ofUrl(getDataSource(), "jdbc:postgresql://first:6432", null, null);
        final PgConnection second = JdbcPgConnection.of(getDataSource(), PgHostImpl.ofUrl("jdbc:postgresql://second:5432"));

        assertThat(first.equals(null)).isFalse();
        //noinspection EqualsBetweenInconvertibleTypes
        assertThat(first.equals(Integer.MAX_VALUE)).isFalse();

        // self
        assertThat(first)
            .isEqualTo(first)
            .hasSameHashCodeAs(first);

        // the same
        assertThat(theSame)
            .isEqualTo(first)
            .hasSameHashCodeAs(first);

        // others
        assertThat(second)
            .isNotEqualTo(first)
            .doesNotHaveSameHashCodeAs(first);

        // another implementation of PgConnection
        final PgConnection connectionMock = mock(PgConnection.class);
        when(connectionMock.getHost())
            .thenReturn(PgHostImpl.ofUrl("jdbc:postgresql://first:6432"));
        assertThat(first).isEqualTo(connectionMock);
    }

    @Test
    void equalsHashCodeShouldAdhereContracts() {
        EqualsVerifier.forClass(JdbcPgConnection.class)
            .withIgnoredFields("dataSource", "ownedPool")
            .verify();
    }

    @Test
    void toStringTest() {
        final PgConnection connection = JdbcPgConnection.of(getDataSource(), PgHostImpl.ofUrl("jdbc:postgresql://primary:5432"));
        assertThat(connection)
            .hasToString("JdbcPgConnection{host=PgHostImpl{pgUrl='jdbc:postgresql://primary:5432', hostName=primary, port=5432, maybePrimary=true}}");
    }

    @Test
    void twoConnectionsDifferentSameHostWithDifferentPortsConsideredNotEqual() {
        final DataSource dataSourceMock = mock(DataSource.class);
        final PgConnection firstPgConnection = JdbcPgConnection.of(dataSourceMock, PgHostImpl.ofUrl("jdbc:postgresql://localhost:5432"));
        final PgConnection secondPgConnection = JdbcPgConnection.of(dataSourceMock, PgHostImpl.ofUrl("jdbc:postgresql://localhost:5431"));

        assertThat(firstPgConnection).isNotEqualTo(secondPgConnection);
    }

    @Test
    void shouldGetUrlFromConnectionMetadata() {
        final PgConnection first = JdbcPgConnection.ofUrl(getDataSource(), null, null, null);
        assertThat(first.getHost())
            .isNotNull()
            .isEqualTo(getHost());

        final PgConnection second = JdbcPgConnection.ofUrl(getDataSource(), "   ", null, null);
        assertThat(second.getHost())
            .isNotNull()
            .isEqualTo(getHost());

        final PgConnection third = JdbcPgConnection.ofUrl(getDataSource(), "jdbc:tc:postgresql:17.6:///demo", null, null);
        assertThat(third.getHost())
            .isNotNull()
            .isEqualTo(getHost());
    }

    @Test
    void ofUrlShouldNotConnectToReplicasOfUrlWithMultipleHosts() {
        final DataSource dataSourceMock = mock(DataSource.class);
        // Hosts of a connection string to replicas cannot be primary: no connection is opened
        assertThatThrownBy(() -> JdbcPgConnection.ofUrl(dataSourceMock, "jdbc:postgresql://host-1:5432,host-2:5432/db?targetServerType=secondary", "user", "password"))
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("Primary host not found among [host-1:5432, host-2:5432]");
        verifyNoInteractions(dataSourceMock);
    }

    @Test
    void ofUrlShouldFindPrimaryHostAmongMultipleHosts() {
        // The hosts are checked in alphabetical order: the container is the primary and goes first, so the other host is never connected to
        final String urlWithMultipleHosts = getUrl().replaceFirst("(//[^/]+)/", "$1,unreachable-host:5432/");
        assertThat(JdbcPgConnection.ofUrl(getDataSource(), urlWithMultipleHosts, getUserName(), getPassword()).getHost())
            .isEqualTo(getHost());
    }

    @Test
    void closeShouldCloseOnlyOwnedDataSource() throws SQLException {
        final BasicDataSource dataSourceMock = mock(BasicDataSource.class);
        JdbcPgConnection.of(dataSourceMock, getHost()).close();
        verifyNoInteractions(dataSourceMock);

        JdbcPgConnection.ofOwned(dataSourceMock, getHost()).close();
        verify(dataSourceMock).close();

        doThrow(new SQLException("Cannot close connection pool")).when(dataSourceMock).close();
        final PgConnection owningConnection = JdbcPgConnection.ofOwned(dataSourceMock, getHost());
        assertThatThrownBy(owningConnection::close)
            .isInstanceOf(PgSqlException.class)
            .hasMessage("Cannot close connection pool")
            .hasCauseInstanceOf(SQLException.class);
    }

    @Test
    void withExceptionWhileObtainingUrlFromMetadata() throws SQLException {
        final DataSource dataSourceMock = mock(DataSource.class);
        try (Connection connectionMock = mock(Connection.class)) {
            when(dataSourceMock.getConnection())
                .thenReturn(connectionMock);
            when(connectionMock.getMetaData())
                .thenThrow(new SQLException("Unable to obtain connection from metadata"));

            assertThatThrownBy(() -> JdbcPgConnection.ofUrl(dataSourceMock, null, null, null))
                .isInstanceOf(PgSqlException.class)
                .hasMessage("Unable to obtain connection from metadata")
                .hasCauseInstanceOf(SQLException.class)
                .hasFieldOrPropertyWithValue("sqlState", null);
        }
    }

    @Test
    void withExceptionWhileClosingDataSourceToHost() {
        final DataSource dataSourceMock = mock(DataSource.class);
        try (MockedConstruction<BasicDataSource> ignored = mockConstruction(BasicDataSource.class,
            (dataSourceToHost, context) -> doThrow(new SQLException("Cannot close connection pool", "08006")).when(dataSourceToHost).close())) {
            // Hosts of a connection string to replicas cannot be primary: the data source to a host is only created and closed,
            // and the error of each host is kept in the resulting exception
            assertThatThrownBy(() -> JdbcPgConnection.ofUrl(dataSourceMock, "jdbc:postgresql://host-1:5432,host-2:5432/db?targetServerType=secondary",
                "user", "password"))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("Primary host not found among [host-1:5432, host-2:5432]")
                .satisfies(e -> assertThat(e.getSuppressed())
                    .hasSize(2)
                    .allSatisfy(s -> assertThat(s)
                        .isInstanceOf(PgSqlException.class)
                        .hasMessage("Cannot close connection pool")
                        .hasCauseInstanceOf(SQLException.class)
                        .hasFieldOrPropertyWithValue("sqlState", "08006")));
        }
        verifyNoInteractions(dataSourceMock);
    }
}
