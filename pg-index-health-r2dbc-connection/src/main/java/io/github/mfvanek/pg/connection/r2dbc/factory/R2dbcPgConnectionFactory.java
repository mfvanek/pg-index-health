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
import io.github.mfvanek.pg.connection.factory.PgConnectionFactory;
import io.github.mfvanek.pg.connection.factory.PgConnectionValidators;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.host.PgUrlValidators;
import io.github.mfvanek.pg.connection.host.R2dbcPgUrlParser;
import io.github.mfvanek.pg.connection.r2dbc.R2dbcPgConnection;
import io.github.mfvanek.pg.model.validation.Validators;
import io.r2dbc.pool.ConnectionPool;
import io.r2dbc.pool.ConnectionPoolConfiguration;
import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import io.r2dbc.spi.ValidationDepth;

import java.time.Duration;
import java.util.Locale;
import java.util.logging.Logger;

/**
 * An R2DBC implementation of the {@link PgConnectionFactory} interface.
 * <p>
 * Every created connection gets its own connection pool with a single connection.
 * The pool validates a connection on the server before giving it out, as the JDBC implementation does.
 * Connecting and logging in to the database takes no longer than 10 seconds.
 * The R2DBC driver for PostgreSQL ({@code org.postgresql:r2dbc-postgresql}) must be on the classpath:
 * it is discovered by {@link ConnectionFactories}.
 * <p>
 * By default, the factory sets the {@code statementTimeout} option to twice the {@link PgConnection#DEFAULT_QUERY_TIMEOUT}, so the database eventually cancels
 * a query that the connection has stopped waiting for; until then the query occupies the only connection of the pool. The driver sends this option as a startup parameter of the connection.
 * If you execute queries with a longer timeout, pass a statement timeout that is not shorter: otherwise the database cancels them earlier.
 * Disable it with {@link #R2dbcPgConnectionFactory(Duration, boolean)} if a connection pooler rejects unknown startup parameters
 * (e.g. PgBouncer without {@code statement_timeout} in {@code ignore_startup_parameters}).
 *
 * @author Ivan Vakhrushev
 * @see R2dbcPgConnection
 * @see R2dbcPgUrlParser
 * @since 0.61.0
 */
public class R2dbcPgConnectionFactory implements PgConnectionFactory {

    private static final Logger LOGGER = Logger.getLogger(R2dbcPgConnectionFactory.class.getName());
    private static final Duration MAX_CREATE_CONNECTION_TIME = Duration.ofSeconds(10L);
    private static final Duration MAX_VALIDATION_TIME = Duration.ofSeconds(5L);
    private static final Duration DEFAULT_STATEMENT_TIMEOUT = PgConnection.DEFAULT_QUERY_TIMEOUT.multipliedBy(2L);
    private static final Duration MIN_STATEMENT_TIMEOUT = Duration.ofMillis(1L);
    private static final Duration MAX_STATEMENT_TIMEOUT = Duration.ofMillis(Integer.MAX_VALUE);

    private final Duration statementTimeout;
    private final boolean statementTimeoutEnabled;

    /**
     * Constructs a new instance of {@code R2dbcPgConnectionFactory} creating connections
     * with the statement timeout twice as long as the default timeout of a query.
     *
     * @see PgConnection#DEFAULT_QUERY_TIMEOUT
     */
    public R2dbcPgConnectionFactory() {
        this(DEFAULT_STATEMENT_TIMEOUT);
    }

    /**
     * Constructs a new instance of {@code R2dbcPgConnectionFactory} creating connections with the given statement timeout.
     *
     * @param statementTimeout the time after which the database cancels a query; must be from 1 to {@link Integer#MAX_VALUE} milliseconds
     *                         (about 24.8 days), the range of {@code statement_timeout} in PostgreSQL
     */
    public R2dbcPgConnectionFactory(final Duration statementTimeout) {
        this(statementTimeout, true);
    }

    /**
     * Constructs a new instance of {@code R2dbcPgConnectionFactory} creating connections with the given statement timeout or without it.
     *
     * @param statementTimeout        the time after which the database cancels a query; must be positive.
     *                                If the statement timeout is enabled, it must be from 1 to {@link Integer#MAX_VALUE} milliseconds
     *                                (about 24.8 days), the range of {@code statement_timeout} in PostgreSQL
     * @param statementTimeoutEnabled whether to set the {@code statementTimeout} option when the URL does not set it
     */
    public R2dbcPgConnectionFactory(final Duration statementTimeout, final boolean statementTimeoutEnabled) {
        PgConnectionValidators.timeoutIsPositive(statementTimeout);
        // The driver sends statementTimeout in whole milliseconds, and PostgreSQL stores statement_timeout as an int:
        // a shorter timeout would turn into 0 (no timeout), a longer one would make the server reject every connection
        if (statementTimeoutEnabled && (statementTimeout.compareTo(MIN_STATEMENT_TIMEOUT) < 0 || statementTimeout.compareTo(MAX_STATEMENT_TIMEOUT) > 0)) {
            throw new IllegalArgumentException("timeout must be from 1 to " + Integer.MAX_VALUE + " milliseconds to be used as a statement timeout");
        }
        this.statementTimeout = statementTimeout;
        this.statementTimeoutEnabled = statementTimeoutEnabled;
    }

    /**
     * {@inheritDoc}
     *
     * @param pgUrl the connection URL to the PostgreSQL database in R2DBC format with a single host; must not be null or blank.
     *              A connection pool in the URL ({@code r2dbc:pool:postgresql://...}) is replaced with the own pool of the factory.
     */
    @Override
    public PgConnection forUrl(final String pgUrl,
                               final String userName,
                               final String password) {
        final PgHost host = PgHostImpl.ofUrl(PgUrlValidators.r2dbcUrlNotBlankAndValid(pgUrl));
        LOGGER.fine(() -> String.format(Locale.ROOT, "Creating %s with pgUrl = %s, userName = %s, password = %s",
            PgConnection.class.getSimpleName(), R2dbcPgUrlParser.maskCredentials(pgUrl), userName, "*****"));
        final ConnectionFactory connectionFactory = connectionFactoryFor(pgUrl, userName, password);
        return R2dbcPgConnection.of(connectionFactory, host);
    }

    /**
     * Provides a pooled {@link ConnectionFactory} configured with the specified PostgreSQL connection URL, username, and password.
     * <p>
     * The pool holds a single connection; all options of the URL are passed to the driver.
     * A connection pool in the URL ({@code r2dbc:pool:postgresql://...}) is replaced with this pool, its options are ignored.
     * Unless the URL sets {@code statementTimeout} or the statement timeout is disabled, it is equal to the statement timeout of the factory.
     *
     * @param pgUrl    the connection URL to the PostgreSQL database in R2DBC format
     *                 (e.g. {@code r2dbc:postgresql://host:5432/db_name}); must not be null or blank
     * @param userName the username for database authentication; must not be null or blank
     * @param password the password for database authentication; must not be null or blank
     * @return a pooled {@link ConnectionFactory} instance configured for the provided PostgreSQL connection details
     * @throws IllegalArgumentException if the URL has invalid format
     */
    public ConnectionFactory connectionFactoryFor(final String pgUrl,
                                                  final String userName,
                                                  final String password) {
        final String pgUrlWithoutPool = R2dbcPgUrlParser.withoutConnectionPool(pgUrl);
        Validators.notBlank(userName, "userName");
        Validators.notBlank(password, "password");
        final ConnectionFactoryOptions urlOptions = ConnectionFactoryOptions.parse(pgUrlWithoutPool);
        final ConnectionFactoryOptions.Builder optionsBuilder = urlOptions.mutate()
            .option(ConnectionFactoryOptions.USER, userName)
            .option(ConnectionFactoryOptions.PASSWORD, password);
        if (statementTimeoutEnabled && !urlOptions.hasOption(ConnectionFactoryOptions.STATEMENT_TIMEOUT)) {
            optionsBuilder.option(ConnectionFactoryOptions.STATEMENT_TIMEOUT, statementTimeout);
        }
        final ConnectionFactoryOptions options = optionsBuilder.build();
        final ConnectionPoolConfiguration poolConfiguration = ConnectionPoolConfiguration.builder(ConnectionFactories.get(options))
            .initialSize(0)
            .maxSize(1)
            .maxCreateConnectionTime(MAX_CREATE_CONNECTION_TIME)
            .validationDepth(ValidationDepth.REMOTE)
            .maxValidationTime(MAX_VALIDATION_TIME)
            .build();
        return new ConnectionPool(poolConfiguration);
    }
}
