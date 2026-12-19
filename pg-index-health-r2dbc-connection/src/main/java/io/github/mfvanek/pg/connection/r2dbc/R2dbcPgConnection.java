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
import io.github.mfvanek.pg.connection.PrimaryHostDeterminer;
import io.github.mfvanek.pg.connection.PrimaryHostDeterminerImpl;
import io.github.mfvanek.pg.connection.factory.ConnectionCredentials;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.host.PgUrlValidators;
import io.github.mfvanek.pg.connection.host.R2dbcPgUrlParser;
import io.github.mfvanek.pg.connection.query.BindMarkers;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.connection.query.SqlQuery;
import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import io.r2dbc.spi.R2dbcException;
import io.r2dbc.spi.Statement;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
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
 * When the timeout expires, the connection stops waiting and closes the R2DBC connection (returns it to the pool),
 * but the database keeps executing the query unless the connection has a statement timeout.
 * If you pass a {@link ConnectionFactory} of your application with a connection pool, the next query of the application
 * may get this connection and wait for the query to finish. Set {@code statementTimeout} of that connection factory
 * not greater than the timeout or use a separate connection factory: {@code R2dbcPgConnectionFactory} sets the statement timeout by default.
 *
 * @author Ivan Vakhrushev
 * @see PgConnection
 * @since 0.61.0
 */
public final class R2dbcPgConnection implements PgConnection {

    /**
     * The default timeout of a query execution.
     */
    public static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(10L);

    private static final Logger LOGGER = Logger.getLogger(R2dbcPgConnection.class.getName());
    private static final PrimaryHostDeterminer PRIMARY_HOST_DETERMINER = new PrimaryHostDeterminerImpl();
    private static final String SERVER_ADDRESS_QUERY = """
        select
            case
                when family(inet_server_addr()) = 4 then host(inet_server_addr())
                when inet_server_addr() is null or inet_server_addr() = '::1'::inet then 'localhost'
            end as host_name,
            host(inet_server_addr()) as server_address,
            coalesce(inet_server_port(), current_setting('port')::integer)::bigint as port,
            current_database()::text as database_name""";

    private final ConnectionFactory connectionFactory;
    private final PgHost host;
    private final Duration timeout;

    private R2dbcPgConnection(final ConnectionFactory connectionFactory,
                              final PgHost host,
                              final Duration timeout) {
        this.connectionFactory = Objects.requireNonNull(connectionFactory, "connectionFactory cannot be null");
        this.host = Objects.requireNonNull(host, "host cannot be null");
        this.timeout = validateTimeout(timeout);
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
     *
     * @throws IllegalStateException if the result is not received within the timeout or the method is called on a non-blocking thread
     */
    @Override
    public <T> List<T> executeQuery(final SqlQuery query,
                                    final Map<String, ?> parameters,
                                    final DbRowExtractor<T> extractor) {
        Objects.requireNonNull(query, "query cannot be null");
        Objects.requireNonNull(extractor, "extractor cannot be null");
        checkBlockingIsAllowed("executeQuery()");
        final List<Object> values = query.resolveParameterValues(parameters);
        final String sql = query.render(BindMarkers.DOLLAR_NUMBERED);
        LOGGER.fine(() -> String.format(Locale.ROOT, "Executing query on host %s with parameters %s: %s", host.getName(), values, sql));
        final List<T> executionResult = select(connectionFactory, timeout, sql, values, extractor);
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
                connectionFactory.create(),
                connection -> execute(connection, sql, values, extractor),
                Connection::close)
            .onErrorMap(R2dbcException.class, R2dbcExceptions::wrap)
            .collectList()
            .block(timeout);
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
            ", timeout=" + timeout +
            '}';
    }

    /**
     * Constructs a {@code PgConnection} object with given connection factory, host and the default timeout.
     *
     * @param connectionFactory a factory for connections to the physical database; must not be null
     * @param host              information about database host; must not be null
     * @return {@code PgConnection}
     * @see #DEFAULT_TIMEOUT
     */
    public static PgConnection of(final ConnectionFactory connectionFactory, final PgHost host) {
        return of(connectionFactory, host, DEFAULT_TIMEOUT);
    }

    /**
     * Constructs a {@code PgConnection} object with given connection factory, host and timeout.
     *
     * @param connectionFactory a factory for connections to the physical database; must not be null
     * @param host              information about database host; must not be null
     * @param timeout           the maximum time to wait for a query result; must be positive
     * @return {@code PgConnection}
     */
    public static PgConnection of(final ConnectionFactory connectionFactory, final PgHost host, final Duration timeout) {
        return new R2dbcPgConnection(connectionFactory, host, timeout);
    }

    /**
     * Constructs a {@code PgConnection} object with given connection factory, connection string and the default timeout.
     * <p>
     * When the connection string does not contain a real host ({@code null}, blank or a Testcontainers URL
     * {@code r2dbc:tc:postgresql:...}), the host is obtained from the database: {@code inet_server_addr()} and {@code inet_server_port()}.
     * It is the IPv4 address on the server side of the connection (e.g. the address of a container inside the Docker network)
     * or {@code localhost} for a connection via a Unix-domain socket or the IPv6 loopback address {@code ::1}
     * (for a Unix-domain socket the port is taken from the {@code port} setting of the server).
     * Other IPv6 addresses are not supported: pass a connection string with the host name instead.
     * <p>
     * When the connection string contains several hosts (e.g. {@code r2dbc:postgresql:failover://host-1:5432,host-2:5432/db?targetServerType=primary}),
     * the primary host is found among them: a connection to each host is opened with the given credentials.
     * The given {@code connectionFactory} must connect to the primary host; it is checked once.
     * <p>
     * In both cases queries are executed, so the method must not be called on a non-blocking thread.
     *
     * @param connectionFactory a factory for connections to the physical database; must not be null
     * @param r2dbcUrl          a connection string to the physical database in R2DBC format; can be null
     * @param userName          the name of the user to connect to each host; required only for a connection string with several hosts
     * @param password          the password of the user; required only for a connection string with several hosts
     * @return {@code PgConnection}
     * @throws IllegalArgumentException if the connection string contains several hosts, but {@code userName} or {@code password} is not given
     * @throws NoSuchElementException   if none of several hosts is the primary
     * @throws IllegalStateException    if a query is executed and the method is called on a non-blocking thread,
     *                                  if the host is obtained from the database and the server address is an IPv6 address other than {@code ::1}
     *                                  or if the connection string contains several hosts and {@code connectionFactory} does not connect to the primary host
     * @see R2dbcPgUrlParser
     * @since 0.61.0
     */
    public static PgConnection ofUrl(final ConnectionFactory connectionFactory,
                                     @Nullable final String r2dbcUrl,
                                     @Nullable final String userName,
                                     @Nullable final String password) {
        Objects.requireNonNull(connectionFactory, "connectionFactory cannot be null");
        if (r2dbcUrl == null || needToGetUrlFromDatabase(r2dbcUrl)) {
            return of(connectionFactory, PgHostImpl.ofUrl(getUrlFromDatabase(connectionFactory)));
        }
        final String validUrl = PgUrlValidators.r2dbcUrlNotBlankAndValid(r2dbcUrl);
        if (!R2dbcPgUrlParser.hasMultipleHosts(validUrl)) {
            return of(connectionFactory, PgHostImpl.ofUrl(validUrl));
        }
        final PgConnection connectionToPrimary = of(connectionFactory, findPrimaryHost(validUrl, userName, password));
        if (!PRIMARY_HOST_DETERMINER.isPrimary(connectionToPrimary)) {
            throw new IllegalStateException("connectionFactory does not connect to the primary host " + connectionToPrimary.getHost().getName() +
                ':' + connectionToPrimary.getHost().getPort());
        }
        return connectionToPrimary;
    }

    private static boolean needToGetUrlFromDatabase(final String r2dbcUrl) {
        return r2dbcUrl.isBlank() ||
            r2dbcUrl.startsWith(R2dbcPgUrlParser.TESTCONTAINERS_PG_URL_PREFIX);
    }

    private static String getUrlFromDatabase(final ConnectionFactory connectionFactory) {
        checkBlockingIsAllowed("ofUrl()");
        final List<String> urls = select(connectionFactory, DEFAULT_TIMEOUT, SERVER_ADDRESS_QUERY, List.of(), row -> {
            final String hostName = row.getObject("host_name", String.class);
            if (hostName == null) {
                // R2DBC URLs with IPv6 addresses are not supported
                throw new IllegalStateException("Server address " + row.getString("server_address") +
                    " is not supported: pass a connection string with the host name");
            }
            return R2dbcPgUrlParser.URL_HEADER + hostName + ':' + row.getLong("port") + '/' + row.getString("database_name");
        });
        return urls.get(0);
    }

    private static PgHost findPrimaryHost(final String pgUrl,
                                          @Nullable final String userName,
                                          @Nullable final String password) {
        if (userName == null || password == null) {
            throw new IllegalArgumentException("userName and password are required for a connection string with several hosts");
        }
        final ConnectionCredentials credentials = ConnectionCredentials.ofUrl(pgUrl, userName, password);
        for (final Map.Entry<String, String> nameAndUrl : credentials.getNameWithPortAndUrlForEachHost()) {
            final PgHost host = PgHostImpl.ofUrl(nameAndUrl.getValue());
            if (isPrimary(host, nameAndUrl.getValue(), userName, password)) {
                return host;
            }
        }
        throw new NoSuchElementException("Primary host not found among " + credentials.getNameWithPortAndUrlForEachHost().stream()
            .map(Map.Entry::getKey)
            .toList());
    }

    private static boolean isPrimary(final PgHost host,
                                     final String pgUrl,
                                     final String userName,
                                     final String password) {
        // Without a pool: each query opens and closes its own connection, so nothing has to be disposed
        final ConnectionFactoryOptions options = ConnectionFactoryOptions.parse(R2dbcPgUrlParser.withoutConnectionPool(pgUrl))
            .mutate()
            .option(ConnectionFactoryOptions.USER, userName)
            .option(ConnectionFactoryOptions.PASSWORD, password)
            .build();
        return PRIMARY_HOST_DETERMINER.isPrimary(of(ConnectionFactories.get(options), host));
    }

    private static Duration validateTimeout(final Duration timeout) {
        Objects.requireNonNull(timeout, "timeout cannot be null");
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("timeout must be positive");
        }
        return timeout;
    }
}
