/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.jdbc.factory;

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.factory.PgConnectionFactory;
import io.github.mfvanek.pg.connection.host.JdbcPgUrlParser;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.jdbc.JdbcPgConnection;
import org.apache.commons.dbcp2.BasicDataSource;

import java.util.Locale;
import java.util.logging.Logger;

/**
 * A JDBC implementation of the {@link PgConnectionFactory} interface.
 * <p>
 * Every created connection gets its own connection pool; closing the connection closes the pool.
 * The pool has up to two connections: the second one is opened only when the first one is busy, e.g. to look for the primary host during a long query.
 * When both are busy, a query waits for a free connection without a limit: its timeout does not include this wait.
 * Connecting and logging in to the database takes no longer than 10 seconds,
 * unless the URL sets the {@code loginTimeout} parameter of the PostgreSQL JDBC driver.
 * Waiting for data from the server takes no longer than {@link PgConnection#DEFAULT_QUERY_TIMEOUT} plus 10%,
 * unless the URL sets the {@code socketTimeout} parameter: set it to execute a query with a timeout longer than the default one.
 *
 * @see JdbcPgConnection
 * @since 0.61.0
 */
public final class JdbcPgConnectionFactory implements PgConnectionFactory {

    private static final Logger LOGGER = Logger.getLogger(JdbcPgConnectionFactory.class.getName());

    /**
     * Constructs a new instance of {@code JdbcPgConnectionFactory}.
     */
    public JdbcPgConnectionFactory() {
        // explicitly declared constructor for javadoc
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PgConnection forUrl(final String pgUrl,
                               final String userName,
                               final String password) {
        final BasicDataSource dataSource = PgConnectionHelper.createDataSource(pgUrl, userName, password);
        LOGGER.fine(() -> String.format(Locale.ROOT, "Creating %s with pgUrl = %s, userName = %s, password = %s",
            PgConnection.class.getSimpleName(), JdbcPgUrlParser.maskCredentials(pgUrl), userName, "*****"));
        return JdbcPgConnection.ofOwned(dataSource, PgHostImpl.ofUrl(pgUrl));
    }
}
