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
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.host.R2dbcPgUrlParser;
import io.github.mfvanek.pg.connection.query.BindMarkers;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.connection.query.SqlQuery;
import io.github.mfvanek.pg.model.validation.Validators;
import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.R2dbcException;
import io.r2dbc.spi.Statement;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
        if (Schedulers.isInNonBlockingThread()) {
            // Checked before subscribing: Reactor checks it in block() only after the query has been sent
            throw new IllegalStateException("executeQuery() is blocking, which is not supported in thread " + Thread.currentThread().getName());
        }
        final List<Object> values = query.resolveParameterValues(parameters);
        final String sql = query.render(BindMarkers.DOLLAR_NUMBERED);
        LOGGER.fine(() -> String.format(Locale.ROOT, "Executing query on host %s with parameters %s: %s", host.getName(), values, sql));
        final List<T> executionResult = Flux.usingWhen(
                connectionFactory.create(),
                connection -> execute(connection, sql, values, extractor),
                Connection::close)
            .onErrorMap(R2dbcException.class, R2dbcExceptions::wrap)
            .collectList()
            .block(timeout);
        LOGGER.fine(() -> "Query completed with result " + executionResult);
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
     *
     * @param connectionFactory a factory for connections to the physical database; must not be null
     * @param r2dbcUrl          a connection string to the physical database in R2DBC format with a single host; must not be null or blank
     * @return {@code PgConnection}
     * @see R2dbcPgUrlParser
     */
    public static PgConnection ofUrl(final ConnectionFactory connectionFactory, final String r2dbcUrl) {
        if (!R2dbcPgUrlParser.supports(Validators.notBlank(r2dbcUrl, "r2dbcUrl"))) {
            throw new IllegalArgumentException("r2dbcUrl has invalid format");
        }
        return of(connectionFactory, PgHostImpl.ofUrl(r2dbcUrl));
    }

    private static Duration validateTimeout(final Duration timeout) {
        Objects.requireNonNull(timeout, "timeout cannot be null");
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("timeout must be positive");
        }
        return timeout;
    }
}
