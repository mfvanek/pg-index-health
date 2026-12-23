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
 * Utility methods for PostgreSQL R2DBC connection URLs in the format of the
 * <a href="https://github.com/pgjdbc/r2dbc-postgresql">r2dbc-postgresql</a> driver.
 * <p>
 * Supported forms:
 * <ul>
 *     <li>a single host: {@code r2dbc:postgresql://host:5432/db_name};</li>
 *     <li>several hosts: {@code r2dbc:postgresql:failover://host-1:5432,host-2:5432/db_name?targetServerType=primary};</li>
 *     <li>both of them with a connection pool ({@code r2dbc:pool:postgresql://...}) and with SSL ({@code r2dbcs:...}).</li>
 * </ul>
 * The port of a host is optional and defaults to {@code 5432}. Credentials ({@code user:password@}) in the URL are skipped.
 * The legacy driver name {@code postgres} ({@code r2dbc:postgres://...}) is not supported, as well as IPv6 addresses.
 * <p>
 * URLs to single hosts built by {@link PgUrlParser#extractNameWithPortAndUrlForEachHost(String)} contain neither {@code failover}
 * nor the connection pool. A common URL built by {@link #buildCommonUrlToPrimary(Set, Map)} has the {@code failover} form
 * without the connection pool; it keeps SSL ({@code r2dbcs:}) when all given URLs use it.
 * Use {@link PgUrlParser#forUrl(String)} when the format of a URL is not known in advance.
 *
 * @author Ivan Vakhrushev
 * @see PgUrlParser
 * @since 0.61.0
 */
public final class R2dbcPgUrlParser {

    /**
     * Header prefix for PostgreSQL R2DBC URLs to a single host.
     */
    public static final String URL_HEADER = "r2dbc:postgresql://";

    /**
     * Header prefix for PostgreSQL R2DBC URLs to several hosts.
     */
    public static final String FAILOVER_URL_HEADER = "r2dbc:postgresql:failover://";

    /**
     * The URL prefix used in Testcontainers to initialize PostgreSQL containers via R2DBC.
     * <p>
     * Such a URL does not contain a real host, so it is not supported by this parser:
     * {@link #supports(String)} returns {@code false} for it.
     *
     * @see <a href="https://java.testcontainers.org/modules/databases/r2dbc/">Testcontainers R2DBC support</a>
     */
    public static final String TESTCONTAINERS_PG_URL_PREFIX = "r2dbc:tc:postgresql:";

    private R2dbcPgUrlParser() {
        throw new UnsupportedOperationException();
    }

    /**
     * Checks if the given URL is a PostgreSQL R2DBC URL in one of the supported forms.
     *
     * @param pgUrl the PostgreSQL connection URL
     * @return {@code true} if the URL starts with one of the supported prefixes; {@code false} for {@code null}
     */
    public static boolean supports(final String pgUrl) {
        return R2dbcPgUrlParserImpl.INSTANCE.supports(pgUrl);
    }

    /**
     * Checks if the given URL contains several hosts, e.g. {@code r2dbc:postgresql:failover://host-1:5432,host-2:5432/db_name}.
     *
     * @param pgUrl the PostgreSQL R2DBC connection URL; must be valid and non-blank
     * @return {@code true} if the URL contains more than one host
     * @throws IllegalArgumentException if the URL is blank or has an unsupported format
     */
    public static boolean hasMultipleHosts(final String pgUrl) {
        return R2dbcPgUrlParserImpl.INSTANCE.extractHostNames(pgUrl).size() > 1;
    }

    /**
     * Hides credentials ({@code user:password@}) and values of the {@code password} and {@code sslPassword} parameters (ignoring case)
     * in the given URL, so it can be logged safely.
     *
     * @param pgUrl the PostgreSQL R2DBC connection URL; must be valid and non-blank
     * @return the URL with masked credentials and passwords or the given URL if it has none of them
     * @see PgUrlParser#maskCredentials(String)
     */
    public static String maskCredentials(final String pgUrl) {
        return R2dbcPgUrlParserImpl.INSTANCE.maskCredentials(pgUrl);
    }

    /**
     * Removes the connection pool from a supported URL:
     * {@code r2dbc:pool:postgresql://host:5432/db} turns into {@code r2dbc:postgresql://host:5432/db}.
     * Parameters of the pool in the URL are kept and ignored by the driver.
     *
     * @param pgUrl the PostgreSQL R2DBC connection URL; must be valid and non-blank
     * @return the URL without the connection pool
     * @throws IllegalArgumentException if the URL is blank or has an unsupported format
     */
    public static String withoutConnectionPool(final String pgUrl) {
        return R2dbcPgUrlParserImpl.INSTANCE.withoutConnectionPool(pgUrl);
    }

    /**
     * Constructs a common (joint) PostgreSQL R2DBC URL for a primary server.
     * <p>
     * Duplicated URLs are ignored.
     *
     * @param firstPgUrl  a first PostgreSQL R2DBC connection URL
     * @param secondPgUrl a second PostgreSQL R2DBC connection URL
     * @param otherPgUrls other PostgreSQL R2DBC connection URLs
     * @return the constructed primary connection URL
     * @see PgUrlParser#buildCommonUrlToPrimary(String, String, String...)
     * @since 0.61.0
     */
    public static String buildCommonUrlToPrimary(final String firstPgUrl, final String secondPgUrl, final String... otherPgUrls) {
        return R2dbcPgUrlParserImpl.INSTANCE.buildCommonUrlToPrimary(firstPgUrl, secondPgUrl, otherPgUrls);
    }

    /**
     * Constructs a common (joint) PostgreSQL R2DBC URL for a primary server.
     *
     * @param pgUrls a set of PostgreSQL R2DBC connection URLs
     * @return the constructed primary connection URL
     * @see PgUrlParser#buildCommonUrlToPrimary(Set)
     */
    public static String buildCommonUrlToPrimary(final Set<String> pgUrls) {
        return R2dbcPgUrlParserImpl.INSTANCE.buildCommonUrlToPrimary(pgUrls);
    }

    /**
     * Constructs a common (joint) PostgreSQL R2DBC URL for a primary server.
     *
     * @param pgUrls        a set of PostgreSQL R2DBC connection URLs
     * @param urlParameters additional parameters to include in the URL; they override the default ones
     * @return the constructed primary connection URL
     * @see PgUrlParser#buildCommonUrlToPrimary(Set, Map)
     */
    public static String buildCommonUrlToPrimary(final Set<String> pgUrls, final Map<String, String> urlParameters) {
        return R2dbcPgUrlParserImpl.INSTANCE.buildCommonUrlToPrimary(pgUrls, urlParameters);
    }
}
