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

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.github.mfvanek.pg.connection.factory.ConnectionCredentials;
import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.host.R2dbcPgUrlParser;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.connection.query.SqlQuery;
import io.github.mfvanek.pg.connection.r2dbc.factory.R2dbcPgConnectionFactory;
import io.github.mfvanek.pg.connection.r2dbc.support.R2dbcAwareTestBase;
import io.r2dbc.pool.ConnectionPool;
import io.r2dbc.pool.ConnectionPoolConfiguration;
import io.r2dbc.postgresql.api.PostgresqlConnection;
import io.r2dbc.postgresql.api.PostgresqlStatement;
import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.R2dbcException;
import io.r2dbc.spi.R2dbcNonTransientResourceException;
import io.r2dbc.spi.Result;
import io.r2dbc.spi.Row;
import io.r2dbc.spi.RowMetadata;
import io.r2dbc.spi.Wrapped;
import nl.jqno.equalsverifier.EqualsVerifier;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeoutException;
import java.util.function.BiFunction;
import java.util.logging.Level;
import java.util.logging.LogRecord;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SuppressWarnings("checkstyle:ClassFanOutComplexity")
class R2dbcPgConnectionTest extends R2dbcAwareTestBase {

    @Test
    void getHostShouldReturnHostOfConnection() {
        assertThat(getR2dbcPgConnection().getHost())
            .isEqualTo(getHost());
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void withInvalidArguments() {
        final PgHost host = getHost();
        assertThatThrownBy(() -> R2dbcPgConnection.of(null, host))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("connectionFactory cannot be null");

        final ConnectionFactory connectionFactory = getConnectionFactory();
        assertThatThrownBy(() -> R2dbcPgConnection.of(connectionFactory, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("host cannot be null");

        assertThatThrownBy(() -> R2dbcPgConnection.ofUrl(null, "r2dbc:postgresql://localhost:5432/postgres", null, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("connectionFactory cannot be null");
        assertThatThrownBy(() -> R2dbcPgConnection.ofUrl(connectionFactory, "jdbc:postgresql://localhost:5432/postgres", null, null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
    }

    @Test
    void ofUrlShouldParseHost() {
        final PgConnection connection = R2dbcPgConnection.ofUrl(getConnectionFactory(), "r2dbc:pool:postgresql://user:password@primary/postgres", null, null);
        assertThat(connection.getHost())
            .isEqualTo(PgHostImpl.ofUrl("jdbc:postgresql://primary:5432"));
    }

    @Test
    void ofUrlShouldGetHostFromDatabaseWhenUrlHasNoRealHost() {
        final ConnectionFactory connectionFactory = getConnectionFactory();
        final String databaseName = getR2dbcUrl().substring(getR2dbcUrl().lastIndexOf('/') + 1);
        final PgHost hostFromDatabase = R2dbcPgConnection.ofUrl(connectionFactory, null, null, null).getHost();
        assertThat(hostFromDatabase.getPgUrl())
            .as("the address of the container inside the Docker network")
            .matches("r2dbc:postgresql://\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}:5432/" + databaseName);
        assertThat(R2dbcPgConnection.ofUrl(connectionFactory, "  ", null, null).getHost())
            .usingRecursiveComparison()
            .isEqualTo(hostFromDatabase);
        assertThat(R2dbcPgConnection.ofUrl(connectionFactory, R2dbcPgUrlParser.TESTCONTAINERS_PG_URL_PREFIX + "17:///db?TC_IMAGE_TAG=17", null, null).getHost())
            .usingRecursiveComparison()
            .isEqualTo(hostFromDatabase);
    }

    @Test
    void ofUrlShouldFailOnNonBlockingThreadWhenHostIsObtainedFromDatabase() {
        final ConnectionFactory connectionFactoryMock = mock(ConnectionFactory.class);
        final Mono<PgConnection> nonBlockingCall = Mono.fromCallable(() -> R2dbcPgConnection.ofUrl(connectionFactoryMock, null, null, null))
            .subscribeOn(Schedulers.parallel());
        assertThatThrownBy(nonBlockingCall::block)
            .isInstanceOf(IllegalStateException.class)
            .hasMessageStartingWith("ofUrl() is blocking, which is not supported in thread parallel-");
        verifyNoInteractions(connectionFactoryMock);
    }

    @Test
    void ofUrlShouldNotConnectToReplicasOfUrlWithMultipleHosts() {
        final ConnectionFactory connectionFactoryMock = mock(ConnectionFactory.class);
        // Hosts of a connection string to replicas cannot be primary: no connection is opened
        assertThatThrownBy(() -> R2dbcPgConnection.ofUrl(connectionFactoryMock, "r2dbc:postgresql:failover://host-1:5432,host-2:5432/db?targetServerType=secondary",
            "user", "password"))
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("Primary host not found among [host-1:5432, host-2:5432]");
        // The user name and password are required: the credentials of the connection string are not used
        assertThatThrownBy(() -> R2dbcPgConnection.ofUrl(connectionFactoryMock,
            "r2dbc:postgresql:failover://app:secret@host-1:5432,host-2:5432/db?targetServerType=secondary", null, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("userName cannot be null");
        verifyNoInteractions(connectionFactoryMock);
    }

    @Test
    void ofUrlShouldFindPrimaryHostAmongMultipleHosts() {
        final ConnectionCredentials credentials = getConnectionCredentials();
        // The hosts are checked in alphabetical order: the container is the primary and goes first, so the other host is never connected to
        final String urlWithMultipleHosts = getR2dbcUrl()
            .replace(R2dbcPgUrlParser.URL_HEADER, R2dbcPgUrlParser.FAILOVER_URL_HEADER)
            .replaceFirst("(//[^/]+)/", "$1,unreachable-host:5432/");
        assertThat(R2dbcPgConnection.ofUrl(getConnectionFactory(), urlWithMultipleHosts, credentials.getUserName(), credentials.getPassword()).getHost())
            .isEqualTo(getHost());
    }

    @ParameterizedTest
    @CsvSource(value = {
        "NULL, r2dbc:postgresql://localhost:5432/db",
        "::1, r2dbc:postgresql://localhost:5432/db",
        "::ffff:172.17.0.2, r2dbc:postgresql://172.17.0.2:5432/db"
    }, nullValues = "NULL")
    void ofUrlShouldMapServerAddressToHostName(final String serverAddress, final String expectedUrl) {
        assertThat(R2dbcPgConnection.ofUrl(connectionFactoryReturning(serverAddress), null, null, null).getHost())
            .isEqualTo(PgHostImpl.ofUrl(expectedUrl));
    }

    @SuppressWarnings("PMD.AvoidUsingHardCodedIP")
    @Test
    void ofUrlShouldFailWhenServerAddressIsIpv6() {
        assertThatThrownBy(() -> R2dbcPgConnection.ofUrl(connectionFactoryReturning("2001:db8::1"), null, null, null))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Server address 2001:db8::1 is not supported: pass a connection string with the host name");
        assertThatThrownBy(() -> R2dbcPgConnection.ofUrl(connectionFactoryReturning("::ffff:1:2"), null, null, null))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Server address ::ffff:1:2 is not supported: pass a connection string with the host name");
    }

    // a connection factory that answers the server address query with the given address
    @SuppressWarnings("unchecked")
    private static ConnectionFactory connectionFactoryReturning(final String serverAddress) {
        final Row row = mock(Row.class);
        when(row.get("server_address", String.class)).thenReturn(serverAddress);
        when(row.get("port", Long.class)).thenReturn(5432L);
        when(row.get("database_name", String.class)).thenReturn("db");
        final Result result = mock(Result.class);
        when(result.map(any(BiFunction.class))).thenAnswer(invocation -> {
            final BiFunction<Row, RowMetadata, ?> mapper = invocation.getArgument(0);
            return Mono.fromCallable(() -> mapper.apply(row, mock(RowMetadata.class)));
        });
        return connectionFactoryWith(mock(Connection.class), Mono.just(result), Mono.empty());
    }

    // a connection factory whose connection answers any query with the given result
    private static ConnectionFactory connectionFactoryWith(final Connection connectionMock, final Mono<Result> result, final Mono<Void> closing) {
        final PostgresqlStatement statement = mock(PostgresqlStatement.class);
        doReturn(result.flux()).when(statement).execute();
        when(connectionMock.createStatement(anyString())).thenReturn(statement);
        doReturn(closing).when(connectionMock).close();
        return connectionFactoryWith(connectionMock);
    }

    private static ConnectionFactory connectionFactoryWith(final Connection connection) {
        final ConnectionFactory connectionFactoryMock = mock(ConnectionFactory.class);
        doReturn(Mono.just(connection)).when(connectionFactoryMock).create();
        return connectionFactoryMock;
    }

    @Test
    void executeQueryShouldBindNamedParametersByOccurrence() {
        final SqlQuery query = SqlQuery.of("""
            select :name::text as name, :count::bigint as count, :name::text || '_' || g::text as label
            from generate_series(1, :count::int) g
            order by g""");
        final Map<String, Object> parameters = Map.of("name", "row", "count", 3L, "unused", "ignored");
        try (LogsCaptor logsCaptor = new LogsCaptor(R2dbcPgConnection.class, Level.FINEST)) {
            final List<String> result = getR2dbcPgConnection().executeQuery(query, parameters,
                row -> row.getString("label") + ':' + row.getString("name") + ':' + row.getLong("count"));
            assertThat(result)
                .containsExactly("row_1:row:3", "row_2:row:3", "row_3:row:3");
            assertThat(logsCaptor.getLogs())
                .extracting(LogRecord::getMessage)
                .satisfiesExactly(
                    m -> assertThat(m).contains("with parameters [row, 3, row, 3]").contains("from generate_series(1, $4::int) g"),
                    m -> assertThat(m).isEqualTo("Query completed with result [row_1:row:3, row_2:row:3, row_3:row:3]"));
        }
    }

    @Test
    void executeQueryWithoutParametersShouldWork() {
        final PgConnection connection = getR2dbcPgConnection();
        final List<Boolean> result = connection.executeQuery(SqlQuery.of("select true as flag"), row -> row.getBoolean("flag"));
        assertThat(result)
            .containsExactly(Boolean.TRUE);

        final List<Long> empty = connection.executeQuery(SqlQuery.of("select 1::bigint as n where false"), row -> row.getLong("n"));
        assertThat(empty)
            .isEmpty();
    }

    @Test
    void executeInvalidQueryShouldThrowPgSqlException() {
        final PgConnection connection = getR2dbcPgConnection();
        final SqlQuery query = SqlQuery.of("select unknown_field from unknown_table where schema = :schema_name_param::text");
        final Map<String, Object> parameters = Map.of("schema_name_param", "s");
        final DbRowExtractor<String> extractor = row -> row.getString("unknown_field");
        assertThatThrownBy(() -> connection.executeQuery(query, parameters, extractor))
            .isInstanceOf(PgSqlException.class)
            .hasCauseInstanceOf(R2dbcException.class)
            .hasMessageContaining("unknown_table")
            .hasFieldOrPropertyWithValue("sqlState", "42P01");
        assertThat(connection.executeQuery(SqlQuery.of("select 1 as n"), row -> row.getLong("n")))
            .as("the connection must be returned to the pool after an error")
            .containsExactly(1L);
    }

    @Test
    void executeQueryShouldCancelQueryOnTimeout() {
        // The only connection of the pool is busy with the query
        final PgConnection connection = getR2dbcPgConnection();
        final SqlQuery backendPid = SqlQuery.of("select pg_backend_pid() as pid");
        final DbRowExtractor<Long> pidExtractor = row -> row.getLong("pid");
        final List<Long> pidBeforeTimeout = connection.executeQuery(backendPid, pidExtractor);

        final SqlQuery query = SqlQuery.of("select pg_sleep(60)::text as s");
        final DbRowExtractor<String> extractor = row -> row.getString("s");
        final Map<String, Object> parameters = Map.of();
        final Duration queryTimeout = Duration.ofMillis(500L);
        assertThatThrownBy(() -> connection.executeQuery(query, parameters, extractor, queryTimeout))
            .isInstanceOf(PgSqlException.class)
            .hasMessage("The query is not completed within PT0.5S")
            .hasFieldOrPropertyWithValue("sqlState", "57014");

        assertThat(connection.executeQuery(backendPid, pidExtractor))
            .as("the busy connection must not return to the pool")
            .isNotEqualTo(pidBeforeTimeout);
        final SqlQuery activeQueries = SqlQuery.of("select count(*) as n from pg_stat_activity where state = 'active' and query = 'select pg_sleep(60)::text as s'");
        Awaitility
            .await()
            .atMost(Duration.ofSeconds(3L))
            .untilAsserted(() -> assertThat(connection.executeQuery(activeQueries, row -> row.getLong("n")))
                .containsExactly(0L));
    }

    @Test
    void executeQueryShouldCloseConnectionOfUnknownTypeOnTimeout() {
        final CompletableFuture<Void> closing = new CompletableFuture<>();
        assertThatQueryTimesOut(connectionFactoryWith(mock(Connection.class), Mono.never(), Mono.fromRunnable(() -> closing.complete(null))));
        assertThat(closing)
            .succeedsWithin(Duration.ofSeconds(3L));
    }

    @Test
    void executeQueryShouldCloseConnectionOnTimeoutWhenDriverIsInaccessible() {
        final CompletableFuture<Void> closing = new CompletableFuture<>();
        final WrappedConnection connectionMock = mock(WrappedConnection.class);
        when(connectionMock.unwrap()).thenThrow(NoClassDefFoundError.class);
        try (LogsCaptor logsCaptor = new LogsCaptor(R2dbcPgConnection.class, Level.WARNING)) {
            assertThatQueryTimesOut(connectionFactoryWith(connectionMock, Mono.never(), Mono.fromRunnable(() -> closing.complete(null))));
            assertThat(closing)
                .succeedsWithin(Duration.ofSeconds(3L));
            assertThat(logsCaptor.getLogs())
                .singleElement()
                .extracting(LogRecord::getMessage)
                .isEqualTo("The timed out query is not cancelled on the server: the R2DBC driver is not accessible");
        }
    }

    @Test
    void executeQueryShouldCloseConnectionAfterCancelRequestOnTimeout() {
        final Queue<String> events = new ConcurrentLinkedQueue<>();
        final PostgresqlConnection connectionMock = mock(PostgresqlConnection.class);
        // The second cancel request is never answered
        when(connectionMock.cancelRequest())
            .thenReturn(Mono.delay(Duration.ofMillis(300L)).then(Mono.fromRunnable(() -> events.add("cancelled"))), Mono.never());
        // Without a pool, only the wrapper knows how to close the connection
        doReturn(Mono.fromRunnable(() -> events.add("closed without the wrapper"))).when(connectionMock).close();
        final WrappedConnection wrapper = mock(WrappedConnection.class);
        when(wrapper.unwrap()).thenReturn(connectionMock);
        final ConnectionFactory connectionFactoryMock = connectionFactoryWith(wrapper, Mono.never(), Mono.fromRunnable(() -> events.add("closed")));
        assertThatQueryTimesOut(connectionFactoryMock);
        Awaitility
            .await()
            .atMost(Duration.ofSeconds(3L))
            .untilAsserted(() -> assertThat(events).containsExactly("cancelled", "closed"));

        assertThatQueryTimesOut(connectionFactoryMock);
        Awaitility
            .await()
            .atMost(Duration.ofSeconds(8L))
            .untilAsserted(() -> assertThat(events).containsExactly("cancelled", "closed", "closed"));
    }

    @Test
    void executeQueryShouldNotAffectSharedConnectionOnTimeout() {
        final ConnectionPool pool = new ConnectionPool(ConnectionPoolConfiguration.builder(((ConnectionPool) getConnectionFactory()).unwrap()).build());
        final Connection pooledConnection = Objects.requireNonNull(pool.create().block());
        // The same as the proxy of SingleConnectionFactory from Spring: it ignores closing and never opens another connection
        final WrappedConnection sharedConnection = wrap(pooledConnection, Mono.empty());
        final WrappedConnection transactionAwareConnection = wrap(sharedConnection, Mono.defer(() -> Mono.from(sharedConnection.close())));

        // The application uses the same connection
        final CompletableFuture<Long> applicationQuery = Flux.from(pooledConnection.createStatement("select pg_backend_pid() as pid from pg_sleep(2)").execute())
            .flatMap(result -> result.map((row, metadata) -> row.get("pid", Long.class)))
            .next()
            .toFuture();
        assertThatQueryTimesOut(connectionFactoryWith(transactionAwareConnection));
        assertThat(applicationQuery)
            .as("the server must not cancel the query of the application")
            .succeedsWithin(Duration.ofSeconds(5L));
        assertThat(R2dbcPgConnection.of(connectionFactoryWith(transactionAwareConnection), getHost())
            .executeQuery(SqlQuery.of("select pg_backend_pid() as pid"), row -> row.getLong("pid")))
            .as("the shared connection must stay open")
            .containsExactly(applicationQuery.join());
        pool.close().block();
    }

    private static WrappedConnection wrap(final Connection connection, final Mono<Void> closing) {
        final WrappedConnection wrapper = mock(WrappedConnection.class);
        when(wrapper.createStatement(anyString()))
            .thenAnswer(invocation -> connection.createStatement(invocation.getArgument(0)));
        doReturn(closing).when(wrapper).close();
        when(wrapper.unwrap()).thenReturn(connection);
        return wrapper;
    }

    private static void assertThatQueryTimesOut(final ConnectionFactory connectionFactory) {
        final PgConnection connection = R2dbcPgConnection.of(connectionFactory, getHost());
        final SqlQuery query = SqlQuery.of("select 1 as n");
        final Map<String, Object> parameters = Map.of();
        final DbRowExtractor<Long> extractor = row -> row.getLong("n");
        final Duration queryTimeout = Duration.ofMillis(100L);
        assertThatThrownBy(() -> connection.executeQuery(query, parameters, extractor, queryTimeout))
            .isInstanceOf(PgSqlException.class)
            .hasMessage("The query is not completed within PT0.1S");
    }

    @Test
    void executeQueryShouldAcceptVeryLongTimeout() {
        assertThat(getR2dbcPgConnection().executeQuery(SqlQuery.of("select 1 as n"), Map.of(), row -> row.getLong("n"), ChronoUnit.FOREVER.getDuration()))
            .containsExactly(1L);
    }

    @Test
    void executeQueryShouldFailWhenConnectionCannotBeObtained() {
        final SqlQuery query = SqlQuery.of("select 1 as n");
        final DbRowExtractor<Long> extractor = row -> row.getLong("n");
        final ConnectionFactory connectionFactoryMock = mock(ConnectionFactory.class);
        // The pool reports a timeout of connecting in this way
        doReturn(Mono.error(new TimeoutException("host does not answer")), Mono.error(new R2dbcNonTransientResourceException("wrong password", "28P01")))
            .when(connectionFactoryMock).create();
        final PgConnection connectionWithMock = R2dbcPgConnection.of(connectionFactoryMock, getHost());
        assertThatThrownBy(() -> connectionWithMock.executeQuery(query, extractor))
            .isInstanceOf(PgSqlException.class)
            .hasMessage("Cannot get a connection: host does not answer")
            .hasFieldOrPropertyWithValue("sqlState", null)
            .hasCauseInstanceOf(TimeoutException.class);
        assertThatThrownBy(() -> connectionWithMock.executeQuery(query, extractor))
            .isInstanceOf(PgSqlException.class)
            .hasMessage("wrong password")
            .hasFieldOrPropertyWithValue("sqlState", "28P01");

        final ConnectionCredentials credentials = getConnectionCredentials();
        final PgConnection closedConnection = new R2dbcPgConnectionFactory().forUrl(getR2dbcUrl(), credentials.getUserName(), credentials.getPassword());
        closedConnection.close();
        assertThatThrownBy(() -> closedConnection.executeQuery(query, extractor))
            .isInstanceOf(PgSqlException.class)
            .hasMessage("Cannot get a connection: Pool has been shut down");
    }

    @Test
    void executeQueryShouldFailOnNonBlockingThread() {
        final ConnectionFactory connectionFactoryMock = mock(ConnectionFactory.class);
        final PgConnection connectionWithMock = R2dbcPgConnection.of(connectionFactoryMock, getHost());
        final SqlQuery query = SqlQuery.of("select 1 as n");
        final Mono<List<Long>> nonBlockingCall = Mono.fromCallable(() -> connectionWithMock.executeQuery(query, row -> row.getLong("n")))
            .subscribeOn(Schedulers.parallel());
        assertThatThrownBy(nonBlockingCall::block)
            .isInstanceOf(IllegalStateException.class)
            .hasMessageStartingWith("executeQuery() is blocking, which is not supported in thread parallel-");
        // The query must not be sent to the database at all
        verifyNoInteractions(connectionFactoryMock);

        final PgConnection connection = getR2dbcPgConnection();
        final Mono<List<Long>> boundedElasticCall = Mono.fromCallable(() -> connection.executeQuery(query, row -> row.getLong("n")))
            .subscribeOn(Schedulers.boundedElastic());
        assertThat(boundedElasticCall.block())
            .containsExactly(1L);
    }

    @Test
    void executeQueryShouldFailWhenParameterIsNotSpecified() {
        final ConnectionFactory connectionFactoryMock = mock(ConnectionFactory.class);
        final PgConnection connection = R2dbcPgConnection.of(connectionFactoryMock, getHost());
        final SqlQuery query = SqlQuery.of("select :schema_name_param::text as s");
        final Map<String, Object> parameters = Map.of();
        final DbRowExtractor<String> extractor = row -> row.getString("s");
        assertThatThrownBy(() -> connection.executeQuery(query, parameters, extractor))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Parameter 'schema_name_param' is not specified");
        verifyNoInteractions(connectionFactoryMock);
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void executeQueryWithInvalidArguments() {
        final PgConnection connection = getR2dbcPgConnection();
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

    @Test
    void closeShouldCloseOnlyOwnedConnectionFactory() {
        final ConnectionPool poolMock = mock(ConnectionPool.class);
        R2dbcPgConnection.of(poolMock, getHost()).close();
        verifyNoInteractions(poolMock);

        final R2dbcException error = mock(R2dbcException.class);
        when(poolMock.close())
            .thenReturn(Mono.error(error), Mono.error(new TimeoutException()));
        final PgConnection owningConnection = R2dbcPgConnection.ofOwned(poolMock, getHost());
        assertThatThrownBy(owningConnection::close)
            .isInstanceOf(PgSqlException.class)
            .hasCause(error);
        assertThatThrownBy(owningConnection::close)
            .isInstanceOf(PgSqlException.class)
            .hasMessage("The connection factory is not closed within PT10S");
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void equalsAndHashCode() {
        final ConnectionFactory connectionFactory = getConnectionFactory();
        final PgConnection first = R2dbcPgConnection.of(connectionFactory, PgHostImpl.ofUrl("r2dbc:postgresql://first:6432"));
        final PgConnection theSame = R2dbcPgConnection.ofUrl(connectionFactory, "r2dbc:postgresql://first:6432/db", null, null);
        final PgConnection second = R2dbcPgConnection.of(connectionFactory, PgHostImpl.ofUrl("r2dbc:postgresql://second:5432"));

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
        EqualsVerifier.forClass(R2dbcPgConnection.class)
            .withIgnoredFields("connectionFactory", "ownedPool")
            .verify();
    }

    @Test
    void toStringTest() {
        final PgConnection connection = R2dbcPgConnection.of(getConnectionFactory(), PgHostImpl.ofUrl("r2dbc:postgresql://user:password@primary:5432"));
        assertThat(connection)
            .hasToString("R2dbcPgConnection{host=PgHostImpl{pgUrl='r2dbc:postgresql://*****@primary:5432', hostName=primary, port=5432, maybePrimary=true}}");
    }

    private interface WrappedConnection extends Connection, Wrapped<Connection> {
    }
}
