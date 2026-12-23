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

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.factory.ConnectionCredentials;
import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import io.github.mfvanek.pg.connection.query.SqlQuery;
import io.github.mfvanek.pg.connection.r2dbc.R2dbcPgConnection;
import io.github.mfvanek.pg.connection.r2dbc.support.R2dbcAwareTestBase;
import io.r2dbc.pool.ConnectionPool;
import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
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
        try (LogsCaptor logsCaptor = new LogsCaptor(R2dbcPgConnectionFactory.class, Level.FINEST)) {
            final PgConnection pgConnection = pgConnectionFactory.forUrl(getR2dbcUrl(), credentials.getUserName(), credentials.getPassword());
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
        try (LogsCaptor logsCaptor = new LogsCaptor(R2dbcPgConnectionFactory.class, Level.FINEST)) {
            final PgConnection pgConnection = pgConnectionFactory.forUrl(pgUrl, credentials.getUserName(), credentials.getPassword());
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

    @Test
    void forUrlShouldValidateUrlBeforeCreatingPool() {
        final CountingPgConnectionFactory countingFactory = new CountingPgConnectionFactory();
        assertThatThrownBy(() -> countingFactory.forUrl("r2dbc:postgresql:failover://host-1,host-2/db_name", "user", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl couldn't contain multiple hosts");
        assertThatThrownBy(() -> countingFactory.forUrl("jdbc:postgresql://localhost:5432/postgres", "user", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
        assertThatThrownBy(() -> countingFactory.forUrl(" ", "user", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot be blank");
        assertThat(countingFactory.createdPools)
            .hasValue(0);
    }

    @Test
    void connectionFactoryForShouldSetStatementTimeout() {
        final ConnectionCredentials credentials = getConnectionCredentials();
        final SqlQuery query = SqlQuery.of("show statement_timeout");
        final PgConnection withDefaultStatementTimeout = R2dbcPgConnection.of(
            pgConnectionFactory.connectionFactoryFor(getR2dbcUrl(), credentials.getUserName(), credentials.getPassword()),
            getHost());
        assertThat(withDefaultStatementTimeout.executeQuery(query, row -> row.getString("statement_timeout")))
            .containsExactly("4min");
        final PgConnection withCustomStatementTimeout = R2dbcPgConnection.of(
            new R2dbcPgConnectionFactory(Duration.ofSeconds(3L)).connectionFactoryFor(getR2dbcUrl(), credentials.getUserName(), credentials.getPassword()),
            getHost());
        assertThat(withCustomStatementTimeout.executeQuery(query, row -> row.getString("statement_timeout")))
            .containsExactly("3s");
        final PgConnection withStatementTimeoutFromUrl = R2dbcPgConnection.of(
            new R2dbcPgConnectionFactory(Duration.ofSeconds(3L)).connectionFactoryFor(getR2dbcUrl() + "?statementTimeout=5s", credentials.getUserName(), credentials.getPassword()),
            getHost());
        assertThat(withStatementTimeoutFromUrl.executeQuery(query, row -> row.getString("statement_timeout")))
            .containsExactly("5s");
        final PgConnection withoutStatementTimeout = R2dbcPgConnection.of(
            new R2dbcPgConnectionFactory(Duration.ofSeconds(3L), false).connectionFactoryFor(getR2dbcUrl(), credentials.getUserName(), credentials.getPassword()),
            getHost());
        assertThat(withoutStatementTimeout.executeQuery(query, row -> row.getString("statement_timeout")))
            .containsExactly("0");
    }

    @Test
    void connectionFactoryForShouldCreatePoolWithSingleConnection() {
        final ConnectionFactory connectionFactory = pgConnectionFactory.connectionFactoryFor(
            "r2dbc:pool:postgresql:failover://host-1:6432,host-2/db_name?targetServerType=primary&maxSize=5", "user", "password");
        assertThat(connectionFactory)
            .isInstanceOfSatisfying(ConnectionPool.class, pool -> {
                assertThat(pool.getMetadata().getName())
                    .isEqualTo("PostgreSQL");
                assertThat(pool.getMetrics())
                    .hasValueSatisfying(m -> assertThat(m.getMaxAllocatedSize()).isEqualTo(1));
            });
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void connectionFactoryForWithInvalidArguments() {
        assertThatThrownBy(() -> pgConnectionFactory.connectionFactoryFor(null, "user", "password"))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("pgUrl cannot be null");
        assertThatThrownBy(() -> pgConnectionFactory.connectionFactoryFor("jdbc:postgresql://localhost:5432/postgres", "user", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
        assertThatThrownBy(() -> pgConnectionFactory.connectionFactoryFor("r2dbc:postgresql://localhost:5432/postgres", " ", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("userName cannot be blank");
        assertThatThrownBy(() -> pgConnectionFactory.connectionFactoryFor("r2dbc:postgresql://localhost:5432/postgres", "user", " "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("password cannot be blank");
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
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("Timeout on blocking read");
        }
    }

    private static final class CountingPgConnectionFactory extends R2dbcPgConnectionFactory {

        private final AtomicInteger createdPools = new AtomicInteger();

        @Override
        public ConnectionFactory connectionFactoryFor(final String pgUrl, final String userName, final String password) {
            createdPools.incrementAndGet();
            return super.connectionFactoryFor(pgUrl, userName, password);
        }
    }
}
