/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.factory;

import io.github.mfvanek.pg.connection.PgConnection;

/**
 * Factory interface for creating PostgreSQL connections.
 * Provides a method to obtain a {@link PgConnection} object for a given PostgreSQL connection URL, username, and password.
 * Implementations are driver-specific.
 */
public interface PgConnectionFactory {

    /**
     * Creates a {@code PgConnection} object using the given PostgreSQL connection URL, username, and password.
     * The method establishes a connection to the specified PostgreSQL database and provides
     * an abstraction for interacting with it.
     * <p>
     * The caller must close the created connection.
     *
     * @param pgUrl the connection URL to the PostgreSQL database; must not be null or blank
     * @param userName the username for database authentication; must not be null or blank
     * @param password the password for database authentication; must not be null or blank
     * @return a {@code PgConnection} object representing the connection to the PostgreSQL database
     */
    PgConnection forUrl(String pgUrl, String userName, String password);
}
