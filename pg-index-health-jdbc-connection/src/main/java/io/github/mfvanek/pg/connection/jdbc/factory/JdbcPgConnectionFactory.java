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

import java.util.Locale;
import java.util.logging.Logger;
import javax.sql.DataSource;

/**
 * A JDBC implementation of the {@link PgConnectionFactory} interface.
 * Provides methods to create PostgreSQL-specific database connections and data sources.
 * This class utilizes internal helper methods to configure and construct {@link PgConnection}
 * and {@link DataSource} instances based on provided connection details.
 * <p>
 * Every created connection gets its own connection pool with a single connection.
 * Connecting and logging in to the database takes no longer than 10 seconds,
 * unless the URL sets the {@code loginTimeout} parameter of the PostgreSQL JDBC driver.
 *
 * @see JdbcPgConnection
 * @since 0.61.0
 */
public class JdbcPgConnectionFactory implements PgConnectionFactory {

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
        final DataSource dataSource = dataSourceFor(pgUrl, userName, password);
        LOGGER.fine(() -> String.format(Locale.ROOT, "Creating %s with pgUrl = %s, userName = %s, password = %s",
            PgConnection.class.getSimpleName(), JdbcPgUrlParser.maskCredentials(pgUrl), userName, "*****"));
        return JdbcPgConnection.of(dataSource, PgHostImpl.ofUrl(pgUrl));
    }

    /**
     * Provides a {@link DataSource} object configured with the specified PostgreSQL connection URL,
     * username, and password. The returned {@code DataSource} can be used to manage and obtain
     * database connections efficiently.
     * <p>
     * Unless the URL sets {@code loginTimeout}, it is equal to 10 seconds. For a URL with several hosts it covers connecting to all of them,
     * so set {@code connectTimeout} less than {@code loginTimeout} in such a URL: otherwise an unreachable host takes the whole time.
     *
     * @param pgUrl the connection URL to the PostgreSQL database; must not be null or blank
     * @param userName the username for database authentication; must not be null or blank
     * @param password the password for database authentication; must not be null or blank
     * @return a {@link DataSource} instance configured for the provided PostgreSQL connection details
     */
    public DataSource dataSourceFor(final String pgUrl,
                                    final String userName,
                                    final String password) {
        return PgConnectionHelper.createDataSource(pgUrl, userName, password);
    }
}
