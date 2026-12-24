/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.r2dbc.factory;

import io.github.mfvanek.pg.connection.HighAvailabilityPgConnection;
import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.PrimaryHostDeterminerImpl;
import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.github.mfvanek.pg.connection.factory.ConnectionCredentials;
import io.github.mfvanek.pg.connection.factory.HighAvailabilityPgConnectionFactoryImpl;
import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import io.github.mfvanek.pg.connection.query.SqlQuery;
import io.github.mfvanek.pg.connection.r2dbc.support.R2dbcAwareTestBase;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.LogRecord;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class R2dbcPgConnectionFactoryTest extends R2dbcAwareTestBase {

    private final R2dbcPgConnectionFactory pgConnectionFactory = new R2dbcPgConnectionFactory();

    @Test
    void forUrlShouldCreateWorkingConnection() {
        final ConnectionCredentials credentials = getConnectionCredentials();
        try (LogsCaptor logsCaptor = new LogsCaptor(R2dbcPgConnectionFactory.class, Level.FINEST);
             PgConnection pgConnection = pgConnectionFactory.forUrl(getR2dbcUrl(), credentials.getUserName(), credentials.getPassword())) {
            assertThat(pgConnection.getHost())
                .isEqualTo(getHost())
                .satisfies(h -> assertThat(h.getPgUrl()).isEqualTo(getR2dbcUrl()));
            assertThat(pgConnection.executeQuery(SqlQuery.of("select current_user::text as u"), row -> row.getString("u")))
                .containsExactly(credentials.getUserName());
            assertThat(logsCaptor.getLogs())
                .extracting(LogRecord::getMessage)
                .containsExactly("Creating PgConnection with pgUrl = " + getR2dbcUrl() + ", userName = " + credentials.getUserName() + ", password = *****");
        }
    }

    @Test
    void forUrlShouldReplaceConnectionPoolAndMaskCredentials() {
        final ConnectionCredentials credentials = getConnectionCredentials();
        final String pgUrl = getR2dbcUrl().replace("r2dbc:postgresql://", "r2dbc:pool:postgresql://other_user:secret@") + "?maxSize=3";
        try (LogsCaptor logsCaptor = new LogsCaptor(R2dbcPgConnectionFactory.class, Level.FINEST);
             PgConnection pgConnection = pgConnectionFactory.forUrl(pgUrl, credentials.getUserName(), credentials.getPassword())) {
            assertThat(pgConnection.getHost())
                .isEqualTo(getHost())
                .satisfies(h -> assertThat(h.getPgUrl()).isEqualTo(pgUrl));
            assertThat(pgConnection.executeQuery(SqlQuery.of("select current_user::text as u"), row -> row.getString("u")))
                .containsExactly(credentials.getUserName());
            assertThat(logsCaptor.getLogs())
                .extracting(LogRecord::getMessage)
                .containsExactly("Creating PgConnection with pgUrl = " + pgUrl.replace("other_user:secret@", "*****@") +
                    ", userName = " + credentials.getUserName() + ", password = *****");
        }
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void forUrlWithInvalidArguments() {
        assertThatThrownBy(() -> pgConnectionFactory.forUrl(null, "user", "password"))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("pgUrl cannot be null");
        assertThatThrownBy(() -> pgConnectionFactory.forUrl("r2dbc:postgresql:failover://host-1,host-2/db_name", "user", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl couldn't contain multiple hosts");
        assertThatThrownBy(() -> pgConnectionFactory.forUrl("jdbc:postgresql://localhost:5432/postgres", "user", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
        assertThatThrownBy(() -> pgConnectionFactory.forUrl(" ", "user", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot be blank");
        assertThatThrownBy(() -> pgConnectionFactory.forUrl("r2dbc:postgresql://localhost:5432/postgres", " ", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("userName cannot be blank");
        assertThatThrownBy(() -> pgConnectionFactory.forUrl("r2dbc:postgresql://localhost:5432/postgres", "user", " "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("password cannot be blank");
    }

    @Test
    void closeShouldCloseOnlyPoolsCreatedByFactory() {
        final ConnectionCredentials credentials = getConnectionCredentials();
        final SqlQuery query = SqlQuery.of("select count(*) as sessions from pg_stat_activity where application_name = 'closed_with_ha_connection'");
        final PgConnection connectionWithOwnFactory = getR2dbcPgConnection();
        try (HighAvailabilityPgConnection ignored = new HighAvailabilityPgConnectionFactoryImpl(pgConnectionFactory, new PrimaryHostDeterminerImpl())
            .ofUrl(getR2dbcUrl() + "?applicationName=closed_with_ha_connection", credentials.getUserName(), credentials.getPassword())) {
            assertThat(connectionWithOwnFactory.executeQuery(query, row -> row.getLong("sessions")))
                .containsExactly(1L);
        }
        // The connection factory of the user stays open
        connectionWithOwnFactory.close();
        Awaitility
            .await()
            .atMost(Duration.ofSeconds(5L))
            .untilAsserted(() -> assertThat(connectionWithOwnFactory.executeQuery(query, row -> row.getLong("sessions")))
                .containsExactly(0L));
    }

    @Test
    void forUrlShouldCreatePoolWithTwoConnections() {
        final ConnectionCredentials credentials = getConnectionCredentials();
        final SqlQuery query = SqlQuery.of("select pg_backend_pid() as pid from pg_sleep(0.5)");
        try (PgConnection pgConnection = pgConnectionFactory
            .forUrl(getR2dbcUrl() + "?applicationName=pool_with_two_connections", credentials.getUserName(), credentials.getPassword())) {
            final CompletableFuture<List<Long>> concurrentQuery = CompletableFuture.supplyAsync(() -> pgConnection.executeQuery(query, row -> row.getLong("pid")));
            assertThat(pgConnection.executeQuery(query, row -> row.getLong("pid")))
                .as("the queries are executed at the same time in different sessions")
                .isNotEqualTo(concurrentQuery.join());

            // As after a restart of the database: the server has closed all idle connections of the pool
            final SqlQuery terminateQuery = SqlQuery.of("""
                select pg_terminate_backend(pid, 5000) as terminated
                from pg_stat_activity
                where application_name = 'pool_with_two_connections'""");
            assertThat(getR2dbcPgConnection().executeQuery(terminateQuery, row -> row.getBoolean("terminated")))
                .containsExactly(Boolean.TRUE, Boolean.TRUE);
            assertThat(pgConnection.executeQuery(query, row -> row.getLong("pid")))
                .hasSize(1);
        }
    }

    @Test
    void forUrlShouldSetStatementTimeout() {
        assertThat(getStatementTimeout(pgConnectionFactory, ""))
            .containsExactly("4min");
        final R2dbcPgConnectionFactory withCustomTimeout = new R2dbcPgConnectionFactory(Duration.ofSeconds(3L));
        assertThat(getStatementTimeout(withCustomTimeout, ""))
            .containsExactly("3s");
        assertThat(getStatementTimeout(withCustomTimeout, "?statementTimeout=5s"))
            .containsExactly("5s");
        assertThat(getStatementTimeout(new R2dbcPgConnectionFactory(Duration.ofSeconds(3L), false), ""))
            .containsExactly("0");
    }

    private static List<String> getStatementTimeout(final R2dbcPgConnectionFactory factory, final String urlParameters) {
        final ConnectionCredentials credentials = getConnectionCredentials();
        try (PgConnection pgConnection = factory.forUrl(getR2dbcUrl() + urlParameters, credentials.getUserName(), credentials.getPassword())) {
            return pgConnection.executeQuery(SqlQuery.of("show statement_timeout"), row -> row.getString("statement_timeout"));
        }
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void constructorWithInvalidTimeout() {
        assertThatThrownBy(() -> new R2dbcPgConnectionFactory(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("timeout cannot be null");
        final Duration zero = Duration.ZERO;
        assertThatThrownBy(() -> new R2dbcPgConnectionFactory(zero))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("timeout must be positive");
        final Duration negative = Duration.ofSeconds(-1L);
        assertThatThrownBy(() -> new R2dbcPgConnectionFactory(negative))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("timeout must be positive");

        final Duration tooShort = Duration.ofNanos(999_999L);
        assertThatThrownBy(() -> new R2dbcPgConnectionFactory(tooShort))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("timeout must be from 1 to 2147483647 milliseconds to be used as a statement timeout");
        final Duration tooLong = Duration.ofMillis(Integer.MAX_VALUE + 1L);
        assertThatThrownBy(() -> new R2dbcPgConnectionFactory(tooLong))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("timeout must be from 1 to 2147483647 milliseconds to be used as a statement timeout");
        // the limits are valid; without the statement timeout any positive timeout is valid
        assertThatCode(() -> new R2dbcPgConnectionFactory(Duration.ofMillis(1L)))
            .doesNotThrowAnyException();
        assertThatCode(() -> new R2dbcPgConnectionFactory(Duration.ofMillis(Integer.MAX_VALUE)))
            .doesNotThrowAnyException();
        assertThatCode(() -> new R2dbcPgConnectionFactory(tooShort, false))
            .doesNotThrowAnyException();
        assertThatCode(() -> new R2dbcPgConnectionFactory(tooLong, false))
            .doesNotThrowAnyException();
    }

    @Test
    void executeQueryShouldFailOnTimeoutWhenHostDoesNotAnswer() throws IOException {
        // Connections are accepted by the operating system, but nobody reads from them
        try (ServerSocket silentHost = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            final PgConnection pgConnection = pgConnectionFactory.forUrl(
                "r2dbc:postgresql://" + silentHost.getInetAddress().getHostAddress() + ':' + silentHost.getLocalPort() + "/postgres", "user", "password");
            final SqlQuery query = SqlQuery.of("select 1 as n");
            final Map<String, Object> parameters = Map.of();
            final Duration queryTimeout = Duration.ofMillis(500L);
            assertThatThrownBy(() -> pgConnection.executeQuery(query, parameters, row -> row.getLong("n"), queryTimeout))
                .isInstanceOf(PgSqlException.class)
                .hasMessage("The query is not completed within PT0.5S")
                .hasFieldOrPropertyWithValue("sqlState", "57014");
        }
    }
}
