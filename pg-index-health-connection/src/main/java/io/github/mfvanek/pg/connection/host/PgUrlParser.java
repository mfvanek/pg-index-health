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

import io.github.mfvanek.pg.model.validation.Validators;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A parser of PostgreSQL connection URLs in the format of a particular driver.
 * <p>
 * Implementations work only with strings and do not depend on any database driver.
 * Use {@link #forUrl(String)} to get a parser for a given URL. The interface is sealed: only the parsers of this library implement it.
 *
 * @see JdbcPgUrlParser
 * @see R2dbcPgUrlParser
 */
public sealed interface PgUrlParser permits AbstractPgUrlParser {

    /**
     * Checks if the given URL has a format supported by this parser.
     *
     * @param pgUrl the PostgreSQL connection URL
     * @return {@code true} if the URL starts with one of the prefixes supported by this parser; {@code false} for {@code null}
     * @since 0.61.0
     */
    boolean supports(String pgUrl);

    /**
     * Extracts host names and ports from a PostgreSQL connection URL.
     *
     * @param pgUrl the PostgreSQL connection URL; must be valid and non-blank
     * @return a list of distinct host-port pairs sorted by host name
     * @since 0.61.0
     */
    List<Map.Entry<String, Integer>> extractHostNames(String pgUrl);

    /**
     * Extracts host-port pairs and builds replica-compatible connection URLs for each host.
     * <p>
     * Every built URL points to a single host, so the primary target server type is replaced with {@code any}.
     * Credentials from the URL ({@code user:password@}) are copied to the built URLs.
     *
     * @param pgUrl the PostgreSQL connection URL; must be valid and non-blank
     * @return a list of host-port pairs and corresponding replica-compatible URLs
     */
    List<Map.Entry<String, String>> extractNameWithPortAndUrlForEachHost(String pgUrl);

    /**
     * Checks if the given PostgreSQL URL points to a replica.
     *
     * @param pgUrl the PostgreSQL connection URL; must be valid and non-blank
     * @return {@code true} if the URL specifies a replica as the target server type
     * @since 0.61.0
     */
    boolean isReplicaUrl(String pgUrl);

    /**
     * Returns the given PostgreSQL URL with the primary as the target server type ({@code targetServerType=primary}).
     * <p>
     * Any other target server type in the URL is replaced; without it the parameter is added.
     * A driver then refuses to connect to a host that is not the primary.
     *
     * @param pgUrl the PostgreSQL connection URL; must be valid and non-blank
     * @return the URL with {@code targetServerType=primary}
     * @since 0.61.0
     */
    String withPrimaryTargetServerType(String pgUrl);

    /**
     * Constructs a common (joint) PostgreSQL URL for a primary server.
     *
     * @param pgUrls        a set of PostgreSQL connection URLs
     * @param urlParameters additional parameters to include in the URL; they override the default ones
     * @return the constructed primary connection URL
     */
    String buildCommonUrlToPrimary(Set<String> pgUrls, Map<String, String> urlParameters);

    /**
     * Hides credentials ({@code user:password@}) and values of the {@code password} and {@code sslpassword} parameters (ignoring case)
     * in the given URL, so it can be logged safely.
     * <p>
     * For example, {@code r2dbc:postgresql://user:secret@host:5432/db} turns into {@code r2dbc:postgresql://*****@host:5432/db}
     * and {@code jdbc:postgresql://host:5432/db?user=x&password=secret} turns into {@code jdbc:postgresql://host:5432/db?user=x&password=*****}.
     * Other parameters of the URL, including {@code user}, are not changed.
     * The characters {@code /}, {@code ?} and {@code #} in the user name and password before the host
     * must be percent-encoded, as the drivers require; otherwise the credentials cannot be found in the URL.
     *
     * @param pgUrl the PostgreSQL connection URL; must be valid and non-blank
     * @return the URL with masked credentials and passwords or the given URL if it has none of them
     * @since 0.61.0
     */
    String maskCredentials(String pgUrl);

    /**
     * Constructs a common (joint) PostgreSQL URL for a primary server.
     *
     * @param pgUrls a set of PostgreSQL connection URLs
     * @return the constructed primary connection URL
     */
    default String buildCommonUrlToPrimary(final Set<String> pgUrls) {
        return buildCommonUrlToPrimary(pgUrls, Map.of());
    }

    /**
     * Constructs a common (joint) PostgreSQL URL for a primary server.
     * <p>
     * Duplicated URLs are ignored.
     *
     * @param firstPgUrl  a first PostgreSQL connection URL
     * @param secondPgUrl a second PostgreSQL connection URL
     * @param otherPgUrls other PostgreSQL connection URLs
     * @return the constructed primary connection URL
     * @since 0.61.0
     */
    default String buildCommonUrlToPrimary(final String firstPgUrl, final String secondPgUrl, final String... otherPgUrls) {
        final Set<String> pgUrls = Stream.concat(Stream.of(firstPgUrl, secondPgUrl), Arrays.stream(otherPgUrls))
            .collect(Collectors.toUnmodifiableSet());
        return buildCommonUrlToPrimary(pgUrls);
    }

    /**
     * Returns the parser that supports the format of the given URL.
     *
     * @param pgUrl the PostgreSQL connection URL; must be valid and non-blank
     * @return the parser of JDBC URLs or the parser of R2DBC URLs
     * @throws IllegalArgumentException if the URL is blank or has a format that no parser supports
     * @since 0.61.0
     */
    static PgUrlParser forUrl(final String pgUrl) {
        Validators.notBlank(pgUrl, "pgUrl");
        if (JdbcPgUrlParserImpl.INSTANCE.supports(pgUrl)) {
            return JdbcPgUrlParserImpl.INSTANCE;
        }
        if (R2dbcPgUrlParserImpl.INSTANCE.supports(pgUrl)) {
            return R2dbcPgUrlParserImpl.INSTANCE;
        }
        throw new IllegalArgumentException("pgUrl has invalid format");
    }
}
