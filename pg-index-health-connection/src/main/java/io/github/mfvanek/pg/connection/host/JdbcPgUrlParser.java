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

import java.util.Map;
import java.util.Set;

/**
 * Utility methods for PostgreSQL JDBC connection URLs, for example
 * {@code jdbc:postgresql://host-1:6432,host-2:6432/db_name?targetServerType=primary}.
 * <p>
 * Every host in the URL must have a port. Credentials ({@code user:password@}) in the URL are not supported, as in the PostgreSQL JDBC driver.
 * Use {@link PgUrlParser#forUrl(String)} when the format of a URL is not known in advance.
 *
 * @author Ivan Vakhrushev
 * @see PgUrlParser
 * @since 0.61.0
 */
public final class JdbcPgUrlParser {

    /**
     * Header prefix for PostgreSQL JDBC URLs.
     */
    public static final String URL_HEADER = "jdbc:postgresql://";

    /**
     * The URL prefix used in Testcontainers to initialize PostgreSQL containers.
     * <p>
     * Testcontainers provides a special JDBC URL format that allows for on-the-fly creation and management
     * of PostgreSQL database containers during tests. This prefix is part of the JDBC URL and signals
     * Testcontainers to handle the lifecycle of the container automatically.
     * </p>
     *
     * @see <a href="https://java.testcontainers.org/modules/databases/jdbc/">Testcontainers JDBC Support</a>
     * @since 0.14.2
     */
    public static final String TESTCONTAINERS_PG_URL_PREFIX = "jdbc:tc:postgresql:";

    private JdbcPgUrlParser() {
        throw new UnsupportedOperationException();
    }

    /**
     * Checks if the given URL is a PostgreSQL JDBC URL.
     *
     * @param pgUrl the PostgreSQL connection URL
     * @return {@code true} if the URL starts with {@link #URL_HEADER}; {@code false} for {@code null}
     */
    public static boolean supports(final String pgUrl) {
        return JdbcPgUrlParserImpl.INSTANCE.supports(pgUrl);
    }

    /**
     * Constructs a common (joint) PostgreSQL JDBC URL for a primary server.
     *
     * @param firstPgUrl  a first PostgreSQL JDBC connection URL
     * @param secondPgUrl a second PostgreSQL JDBC connection URL
     * @return the constructed primary connection URL
     * @see PgUrlParser#buildCommonUrlToPrimary(String, String)
     */
    public static String buildCommonUrlToPrimary(final String firstPgUrl, final String secondPgUrl) {
        return JdbcPgUrlParserImpl.INSTANCE.buildCommonUrlToPrimary(firstPgUrl, secondPgUrl);
    }

    /**
     * Constructs a common (joint) PostgreSQL JDBC URL for a primary server.
     *
     * @param firstPgUrl    a first PostgreSQL JDBC connection URL
     * @param secondPgUrl   a second PostgreSQL JDBC connection URL
     * @param urlParameters additional parameters to include in the URL; they override the default ones
     * @return the constructed primary connection URL
     * @see PgUrlParser#buildCommonUrlToPrimary(String, String, Map)
     */
    public static String buildCommonUrlToPrimary(final String firstPgUrl, final String secondPgUrl, final Map<String, String> urlParameters) {
        return JdbcPgUrlParserImpl.INSTANCE.buildCommonUrlToPrimary(firstPgUrl, secondPgUrl, urlParameters);
    }

    /**
     * Constructs a common (joint) PostgreSQL JDBC URL for a primary server.
     *
     * @param pgUrls a set of PostgreSQL JDBC connection URLs
     * @return the constructed primary connection URL
     * @see PgUrlParser#buildCommonUrlToPrimary(Set)
     */
    public static String buildCommonUrlToPrimary(final Set<String> pgUrls) {
        return JdbcPgUrlParserImpl.INSTANCE.buildCommonUrlToPrimary(pgUrls);
    }

    /**
     * Constructs a common (joint) PostgreSQL JDBC URL for a primary server.
     *
     * @param pgUrls        a set of PostgreSQL JDBC connection URLs
     * @param urlParameters additional parameters to include in the URL; they override the default ones
     * @return the constructed primary connection URL
     * @see PgUrlParser#buildCommonUrlToPrimary(Set, Map)
     */
    public static String buildCommonUrlToPrimary(final Set<String> pgUrls, final Map<String, String> urlParameters) {
        return JdbcPgUrlParserImpl.INSTANCE.buildCommonUrlToPrimary(pgUrls, urlParameters);
    }
}
