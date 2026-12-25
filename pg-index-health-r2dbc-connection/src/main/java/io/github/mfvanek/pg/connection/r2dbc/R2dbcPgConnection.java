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
import io.github.mfvanek.pg.connection.PrimaryHostFinder;
import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.github.mfvanek.pg.connection.factory.PgConnectionValidators;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.host.PgUrlValidators;
import io.github.mfvanek.pg.connection.host.R2dbcPgUrlParser;
import io.github.mfvanek.pg.connection.query.BindMarkers;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.connection.query.SqlQuery;
import io.r2dbc.pool.ConnectionPool;
import io.r2dbc.postgresql.api.PostgresqlConnection;
import io.r2dbc.spi.Closeable;
import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import io.r2dbc.spi.R2dbcException;
import io.r2dbc.spi.Statement;
import io.r2dbc.spi.Wrapped;
import org.jspecify.annotations.Nullable;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;
import java.util.logging.Logger;

/**
 * An R2DBC implementation of {@code PgConnection} interface on top of a {@link ConnectionFactory} with awareness of real host.
 * <p>
 * Queries are executed synchronously: the result is awaited for no longer than the given timeout.
 * Do not call {@link #executeQuery(SqlQuery, Map, DbRowExtractor)} on a non-blocking thread (e.g. a Reactor event loop thread):
 * Reactor forbids blocking there. In a reactive application, move the call to a thread that allows blocking, for example:
 * <pre>{@code
 * Mono.fromCallable(() -> check.check(pgContext))
 *     .subscribeOn(Schedulers.boundedElastic());
 * }</pre>
 * <p>
 * When the timeout expires, the query is cancelled on the server, and then the physical connection that executed it is closed.
 * It does not return to a connection pool, also to the one of your application: the pool opens a new connection when it needs it.
 * A connection that your {@link ConnectionFactory} shares between queries (e.g. {@code SingleConnectionFactory} from Spring
 * with a close-suppressing proxy) stays open.
 * If the server does not receive the cancel request (e.g. it does not accept new connections), it executes the query until it finishes
 * or exceeds the statement timeout: {@code R2dbcPgConnectionFactory} sets this timeout by default.
 *
 * @author Ivan Vakhrushev
 * @see PgConnection
 * @since 0.61.0
 */
public final class R2dbcPgConnection implements PgConnection {

    private static final Logger LOGGER = Logger.getLogger(R2dbcPgConnection.class.getName());
    private static final String SERVER_ADDRESS_QUERY = """
        select
            host(inet_server_addr()) as server_address,
            coalesce(inet_server_port(), current_setting('port')::integer)::bigint as port,
            current_database()::text as database_name""";
    private static final Duration CLOSE_TIMEOUT = Duration.ofSeconds(10L);
    private static final Duration CANCEL_TIMEOUT = Duration.ofSeconds(5L);
    private static final String QUERY_CANCELED = "57014";
    private static final String IPV4_MAPPED_IPV6_PREFIX = "::ffff:";

    private final ConnectionFactory connectionFactory;
    private final PgHost host;
    @Nullable
    private final Closeable ownedPool;

    private R2dbcPgConnection(final ConnectionFactory connectionFactory,
                              final PgHost host,
                              @Nullable final Closeable ownedPool) {
        this.connectionFactory = validateConnectionFactory(connectionFactory);
        this.host = Objects.requireNonNull(host, "host cannot be null");
        this.ownedPool = ownedPool;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PgHost getHost() {
        return host;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The timeout includes the time to connect to the database.
     *
     * @throws PgSqlException        if the query fails, a connection cannot be obtained or the result is not received within the timeout
     *                               (SQLSTATE {@code 57014} in the last case)
     * @throws IllegalStateException if the method is called on a non-blocking thread
     */
    @Override
    public <T> List<T> executeQuery(final SqlQuery query,
                                    final Map<String, ?> parameters,
                                    final DbRowExtractor<T> extractor,
                                    final Duration queryTimeout) {
        Objects.requireNonNull(query, "query cannot be null");
        Objects.requireNonNull(extractor, "extractor cannot be null");
        PgConnectionValidators.timeoutIsPositive(queryTimeout);
        checkBlockingIsAllowed("executeQuery()");
        final List<Object> values = query.resolveParameterValues(parameters);
        final String sql = query.render(BindMarkers.DOLLAR_NUMBERED);
        LOGGER.fine(() -> String.format(Locale.ROOT, "Executing query on host %s with parameters %s: %s", host.getName(), values, sql));
        final List<T> executionResult = select(connectionFactory, queryTimeout, sql, values, extractor);
        LOGGER.fine(() -> "Query completed with result " + executionResult);
        return executionResult;
    }

    private static void checkBlockingIsAllowed(final String methodName) {
        if (Schedulers.isInNonBlockingThread()) {
            // Checked before subscribing: Reactor checks it in block() only after the query has been sent
            throw new IllegalStateException(methodName + " is blocking, which is not supported in thread " + Thread.currentThread().getName());
        }
    }

    private static <T> List<T> select(final ConnectionFactory connectionFactory,
                                      final Duration timeout,
                                      final String sql,
                                      final List<Object> values,
                                      final DbRowExtractor<T> extractor) {
        final List<T> executionResult = Flux.usingWhen(
                Mono.from(connectionFactory.create())
                    .onErrorMap(e -> !(e instanceof R2dbcException), e -> new PgSqlException("Cannot get a connection: " + e.getMessage(), null, e)),
                connection -> execute(connection, sql, values, extractor),
                Connection::close,
                (connection, error) -> connection.close(),
                R2dbcPgConnection::cancelQuery)
            .onErrorMap(R2dbcException.class, R2dbcExceptions::wrap)
            .collectList()
            .timeout(Collections.min(List.of(timeout, MAX_QUERY_TIMEOUT)))
            .onErrorMap(TimeoutException.class, e -> new PgSqlException("The query is not completed within " + timeout, QUERY_CANCELED, e))
            .block();
        return Objects.requireNonNull(executionResult);
    }

    private static <T> Flux<T> execute(final Connection connection,
                                       final String sql,
                                       final List<Object> values,
                                       final DbRowExtractor<T> extractor) {
        final Statement statement = connection.createStatement(sql);
        for (int i = 0; i < values.size(); ++i) {
            statement.bind(i, values.get(i));
        }
        return Flux.from(statement.execute())
            .concatMap(result -> result.map((row, metadata) -> extractor.extractData(R2dbcDbRow.of(row))));
    }

    private static Publisher<Void> cancelQuery(final Connection connection) {
        final List<Object> layers = unwrapAll(connection);
        if (layers.get(layers.size() - 1) instanceof final PostgresqlConnection physicalConnection) {
            // Not at the same time: a connection pooler (e.g. PgBouncer) cannot cancel a query of a client that has already disconnected
            return Flux.concatDelayError(physicalConnection.cancelRequest().timeout(CANCEL_TIMEOUT),
                closeAfterCancel(connection, physicalConnection, layers.stream().anyMatch(R2dbcPgConnection::isPooled)));
        }
        return connection.close();
    }

    private static Publisher<Void> closeAfterCancel(final Connection connection,
                                                    final PostgresqlConnection physicalConnection,
                                                    final boolean pooled) {
        if (pooled) {
            // The server may still be executing the query, so the pool must not give this connection out again: it removes a closed connection
            return Mono.whenDelayError(physicalConnection.close(), connection.close());
        }
        // Closes the physical connection unless the connection factory shares it between queries: nobody would open a shared connection again
        return connection.close();
    }

    private static List<Object> unwrapAll(final Connection connection) {
        final List<Object> layers = new ArrayList<>();
        layers.add(connection);
        Object target = connection;
        // Not unwrap(Class): the connection of TransactionAwareConnectionFactoryProxy from Spring ignores its argument
        while (target instanceof final Wrapped<?> wrapped && !(target instanceof PostgresqlConnection)) {
            target = wrapped.unwrap();
            layers.add(target);
        }
        return layers;
    }

    private static boolean isPooled(final Object connection) {
        // The class of a pooled connection is not public
        return ConnectionPool.class.getPackageName().equals(connection.getClass().getPackageName());
    }

    /**
     * {@inheritDoc}
     * <p>
     * Only a connection created with {@code ofOwned(...)} owns its connection factory.
     *
     * @throws PgSqlException        if the connection factory cannot be closed or is not closed within 10 seconds
     * @throws IllegalStateException if the method is called on a non-blocking thread
     * @since 0.61.0
     */
    @Override
    public void close() {
        if (ownedPool != null) {
            Mono.from(ownedPool.close())
                .onErrorMap(R2dbcException.class, R2dbcExceptions::wrap)
                .timeout(CLOSE_TIMEOUT)
                .onErrorMap(TimeoutException.class, e -> new PgSqlException("The connection factory is not closed within " + CLOSE_TIMEOUT, null, e))
                .block();
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }

        if (!(other instanceof final PgConnection that)) {
            return false;
        }

        return Objects.equals(host, that.getHost());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return Objects.hashCode(host);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return R2dbcPgConnection.class.getSimpleName() + '{' +
            "host=" + host +
            '}';
    }

    /**
     * Constructs a {@code PgConnection} object with given connection factory and host.
     * <p>
     * The connection factory belongs to the caller: closing the connection does not close it.
     *
     * @param connectionFactory a factory for connections to the physical database; must not be null
     * @param host              information about database host; must not be null
     * @return {@code PgConnection}
     */
    public static PgConnection of(final ConnectionFactory connectionFactory, final PgHost host) {
        return new R2dbcPgConnection(connectionFactory, host, null);
    }

    /**
     * Constructs a {@code PgConnection} object that owns the given connection factory: closing the connection closes the connection factory.
     *
     * @param connectionFactory a closeable factory for connections to the physical database, e.g. a connection pool; must not be null
     * @param host              information about database host; must not be null
     * @param <T>               the type of the connection factory
     * @return {@code PgConnection}
     * @since 0.61.0
     */
    public static <T extends ConnectionFactory & Closeable> PgConnection ofOwned(final T connectionFactory, final PgHost host) {
        return new R2dbcPgConnection(connectionFactory, host, connectionFactory);
    }

    /**
     * Constructs a {@code PgConnection} object with given connection factory and connection string.
     * <p>
     * When the connection string does not contain a real host ({@code null}, blank or a Testcontainers URL
     * {@code r2dbc:tc:postgresql:...}), the host is obtained from the database: {@code inet_server_addr()} and {@code inet_server_port()}.
     * It is the IPv4 address on the server side of the connection (e.g. the address of a container inside the Docker network),
     * also when it is seen as an IPv4-mapped IPv6 address ({@code ::ffff:172.17.0.2}),
     * or {@code localhost} for a connection via a Unix-domain socket or the IPv6 loopback address {@code ::1}
     * (for a Unix-domain socket the port is taken from the {@code port} setting of the server).
     * Other IPv6 addresses are not supported: pass a connection string with the host name instead.
     * Obtaining the host takes no longer than {@link PgConnection#DEFAULT_QUERY_TIMEOUT}, including connecting to the database
     * and, for a Testcontainers URL, starting the container.
     * <p>
     * When the connection string contains several hosts (e.g. {@code r2dbc:postgresql:failover://host-1:5432,host-2:5432/db?targetServerType=primary}),
     * the primary host is found among them with {@link PrimaryHostFinder}: a connection to each host is opened with the given credentials.
     * The given {@code connectionFactory} must connect to the primary host.
     * <p>
     * In both cases queries are executed, so the method must not be called on a non-blocking thread.
     *
     * @param connectionFactory a factory for connections to the physical database; must not be null
     * @param r2dbcUrl          a connection string to the physical database in R2DBC format; can be null
     * @param userName          the name of the user to connect to each host of a connection string with several hosts;
     *                          required (not null or blank) for such a connection string, ignored otherwise
     * @param password          the password of the user; required (not null or blank) for a connection string with several hosts, ignored otherwise
     * @return {@code PgConnection}
     * @throws NullPointerException             if the connection string contains several hosts and {@code userName} or {@code password} is null
     * @throws IllegalArgumentException         if the connection string contains several hosts and {@code userName} or {@code password} is blank
     * @throws java.util.NoSuchElementException if none of several hosts is the primary
     * @throws PgSqlException                   if the host cannot be obtained from the database or is not obtained in time
     * @throws IllegalStateException            if a query is executed and the method is called on a non-blocking thread
     *                                          or if the host is obtained from the database and the server address is an IPv6 address other than {@code ::1}
     * @see R2dbcPgUrlParser
     * @see PrimaryHostFinder
     * @since 0.61.0
     */
    @SuppressWarnings("NullAway")
    public static PgConnection ofUrl(final ConnectionFactory connectionFactory,
                                     @Nullable final String r2dbcUrl,
                                     @Nullable final String userName,
                                     @Nullable final String password) {
        final String pgUrl = getPgUrl(connectionFactory, r2dbcUrl);

        if (!R2dbcPgUrlParser.hasMultipleHosts(pgUrl)) {
            return of(connectionFactory, PgHostImpl.ofUrl(pgUrl));
        }

        final PgHost primaryHost = PrimaryHostFinder.findPrimaryHost(pgUrl, userName, password, R2dbcPgConnection::testHost);
        return of(connectionFactory, primaryHost);
    }

    private static String getPgUrl(final ConnectionFactory connectionFactory, @Nullable final String r2dbcUrl) {
        if (r2dbcUrl == null || needToGetUrlFromDatabase(r2dbcUrl)) {
            return getUrlFromDatabase(validateConnectionFactory(connectionFactory));
        }
        return PgUrlValidators.r2dbcUrlNotBlankAndValid(r2dbcUrl);
    }

    private static ConnectionFactory validateConnectionFactory(final ConnectionFactory connectionFactory) {
        return Objects.requireNonNull(connectionFactory, "connectionFactory cannot be null");
    }

    private static boolean needToGetUrlFromDatabase(final String r2dbcUrl) {
        return r2dbcUrl.isBlank() ||
            r2dbcUrl.startsWith(R2dbcPgUrlParser.TESTCONTAINERS_PG_URL_PREFIX);
    }

    private static String getUrlFromDatabase(final ConnectionFactory connectionFactory) {
        checkBlockingIsAllowed("ofUrl()");
        final List<String> urls = select(connectionFactory, DEFAULT_QUERY_TIMEOUT, SERVER_ADDRESS_QUERY, List.of(),
            row -> R2dbcPgUrlParser.URL_HEADER + toHostName(row.getObject("server_address", String.class)) + ':' + row.getLong("port") + '/' +
                row.getString("database_name"));
        return urls.get(0);
    }

    @SuppressWarnings("PMD.AvoidUsingHardCodedIP") // the loopback address is only compared with the server address
    private static String toHostName(@Nullable final String serverAddress) {
        // A Unix-domain socket has no address
        if (serverAddress == null || "::1".equals(serverAddress)) {
            return "localhost";
        }
        // An IPv4 address seen through a dual-stack socket, e.g. ::ffff:172.17.0.2
        final String address = serverAddress.startsWith(IPV4_MAPPED_IPV6_PREFIX) ? serverAddress.substring(IPV4_MAPPED_IPV6_PREFIX.length()) : serverAddress;
        if (address.indexOf(':') != -1) {
            // R2DBC URLs with IPv6 addresses are not supported
            throw new IllegalStateException("Server address " + serverAddress + " is not supported: pass a connection string with the host name");
        }
        return address;
    }

    private static boolean testHost(final PgHost host,
                                    final String userName,
                                    final String password,
                                    final Predicate<PgConnection> check) {
        // Without a pool: each query opens and closes its own connection, so nothing has to be disposed
        final ConnectionFactoryOptions.Builder options = ConnectionFactoryOptions.parse(R2dbcPgUrlParser.withoutConnectionPool(host.getPgUrl()))
            .mutate()
            .option(ConnectionFactoryOptions.USER, userName)
            .option(ConnectionFactoryOptions.PASSWORD, password);
        return check.test(of(ConnectionFactories.get(options.build()), host));
    }
}
