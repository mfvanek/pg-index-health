/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.r2dbc.support;

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.factory.ConnectionCredentials;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.r2dbc.R2dbcPgConnection;
import io.github.mfvanek.pg.testing.PostgreSqlContainerWrapper;
import io.r2dbc.pool.ConnectionPool;
import io.r2dbc.pool.ConnectionPoolConfiguration;
import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;

/**
 * Base class for tests that query the PostgreSQL container through R2DBC.
 */
public abstract class R2dbcAwareTestBase {

    private static final PostgreSqlContainerWrapper POSTGRES = PostgreSqlContainerWrapper.withDefaultVersion();
    private static final ConnectionFactory CONNECTION_FACTORY = createConnectionFactory();

    /**
     * Retrieves the R2DBC URL of the PostgreSQL container.
     *
     * @return the R2DBC URL
     */
    protected static String getR2dbcUrl() {
        return POSTGRES.getR2dbcUrl();
    }

    /**
     * Retrieves the credentials of the PostgreSQL container with its R2DBC URL.
     *
     * @return {@link ConnectionCredentials}
     */
    protected static ConnectionCredentials getConnectionCredentials() {
        return ConnectionCredentials.ofUrl(getR2dbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    /**
     * Retrieves the host of the PostgreSQL container built from its R2DBC URL.
     *
     * @return {@link PgHost}
     */
    protected static PgHost getHost() {
        return PgHostImpl.ofUrl(getR2dbcUrl());
    }

    /**
     * Retrieves a pooled R2DBC connection factory to the PostgreSQL container.
     *
     * @return {@link ConnectionFactory}
     */
    protected static ConnectionFactory getConnectionFactory() {
        return CONNECTION_FACTORY;
    }

    /**
     * Retrieves an R2DBC connection to the PostgreSQL container.
     *
     * @return {@link PgConnection}
     */
    protected static PgConnection getR2dbcPgConnection() {
        return R2dbcPgConnection.of(CONNECTION_FACTORY, getHost());
    }

    private static ConnectionFactory createConnectionFactory() {
        final ConnectionFactoryOptions options = ConnectionFactoryOptions.parse(getR2dbcUrl())
            .mutate()
            .option(ConnectionFactoryOptions.USER, POSTGRES.getUsername())
            .option(ConnectionFactoryOptions.PASSWORD, POSTGRES.getPassword())
            .build();
        return new ConnectionPool(ConnectionPoolConfiguration.builder(ConnectionFactories.get(options))
            .initialSize(0)
            .maxSize(1)
            .build());
    }
}
