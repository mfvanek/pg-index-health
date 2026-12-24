/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

/**
 * Defines the {@code io.github.mfvanek.pg.connection.r2dbc} module, an R2DBC implementation of connections to PostgreSQL hosts.
 * <p>
 * The module provides a {@code PgConnection} on top of an R2DBC {@code ConnectionFactory}, a factory for creating it
 * with an R2DBC connection pool and an adapter of an R2DBC {@code Row} to {@code DbRow}.
 * The R2DBC driver for PostgreSQL ({@code org.postgresql:r2dbc-postgresql}) must be added by the application, so it is required only at compile time.
 * <p>
 * {@code r2dbc.spi} is an automatic module (r2dbc-spi has no module descriptor), so it is not required transitively:
 * a module that passes its own {@code ConnectionFactory} to this module declares {@code requires r2dbc.spi} itself.
 */
module io.github.mfvanek.pg.connection.r2dbc {
    requires transitive io.github.mfvanek.pg.connection;
    requires r2dbc.spi;
    requires org.jspecify;
    requires io.github.mfvanek.pg.model;
    requires java.logging;
    requires org.reactivestreams;
    requires reactor.core;
    requires r2dbc.pool;
    requires static r2dbc.postgresql;

    exports io.github.mfvanek.pg.connection.r2dbc;
    exports io.github.mfvanek.pg.connection.r2dbc.factory;
}
