/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.host;

/**
 * Utility class providing validation methods for PostgreSQL connection string (URL).
 */
public final class PgUrlValidators {

    private PgUrlValidators() {
        throw new UnsupportedOperationException();
    }

    /**
     * Validates that a PostgreSQL JDBC URL is not blank and has a valid format.
     *
     * @param pgUrl the PostgreSQL JDBC URL to validate; must not be null or blank
     * @return the validated PostgreSQL JDBC URL
     * @throws IllegalArgumentException if the URL is blank or is not supported by {@link JdbcPgUrlParser}
     * @since 0.61.0
     */
    public static String jdbcUrlNotBlankAndValid(final String pgUrl) {
        JdbcPgUrlParserImpl.INSTANCE.validate(pgUrl);
        return pgUrl;
    }

    /**
     * Validates that a PostgreSQL R2DBC URL is not blank and has a valid format.
     *
     * @param pgUrl the PostgreSQL R2DBC URL to validate; must not be null or blank
     * @return the validated PostgreSQL R2DBC URL
     * @throws IllegalArgumentException if the URL is blank or is not supported by {@link R2dbcPgUrlParser}
     * @since 0.61.0
     */
    public static String r2dbcUrlNotBlankAndValid(final String pgUrl) {
        R2dbcPgUrlParserImpl.INSTANCE.validate(pgUrl);
        return pgUrl;
    }

    /**
     * Validates that a port number is within the acceptable range (1024–65535).
     *
     * @param port the port number to validate
     * @return the validated port number
     * @throws IllegalArgumentException if the port number is outside the acceptable range
     */
    static int portInAcceptableRange(final int port) {
        // https://en.wikipedia.org/wiki/List_of_TCP_and_UDP_port_numbers
        if (port < 1024 || port > 65_535) {
            throw new IllegalArgumentException("the port number must be in the range from 1024 to 65535");
        }
        return port;
    }
}
