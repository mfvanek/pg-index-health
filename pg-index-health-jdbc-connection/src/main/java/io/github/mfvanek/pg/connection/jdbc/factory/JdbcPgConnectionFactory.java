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
        // Log only after validation: a valid JDBC URL cannot contain credentials, while an invalid one (e.g. an R2DBC URL) may
        LOGGER.fine(() -> String.format(Locale.ROOT, "Creating %s with pgUrl = %s, userName = %s, password = %s",
            PgConnection.class.getSimpleName(), pgUrl, userName, "*****"));
        return JdbcPgConnection.of(dataSource, PgHostImpl.ofUrl(pgUrl));
    }

    /**
     * Provides a {@link DataSource} object configured with the specified PostgreSQL connection URL,
     * username, and password. The returned {@code DataSource} can be used to manage and obtain
     * database connections efficiently.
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
