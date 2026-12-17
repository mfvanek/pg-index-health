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

import java.util.List;
import java.util.Map;

/**
 * An implementation of {@link PgUrlParser} for PostgreSQL R2DBC connection URLs.
 *
 * @author Ivan Vakhrushev
 * @see R2dbcPgUrlParser
 * @since 0.61.0
 */
final class R2dbcPgUrlParserImpl extends AbstractPgUrlParser {

    /**
     * The only instance of the parser.
     */
    static final R2dbcPgUrlParserImpl INSTANCE = new R2dbcPgUrlParserImpl();

    private static final String FAILOVER_PROTOCOL = ":failover";
    private static final String POOL_DRIVER = "pool:";
    private static final String SSL_SCHEME = "r2dbcs:";
    private static final String SSL_FAILOVER_URL_HEADER = "r2dbcs:postgresql:failover://";
    private static final int DEFAULT_PORT = 5432;

    private R2dbcPgUrlParserImpl() {
        super(
            List.of(
                R2dbcPgUrlParser.URL_HEADER,
                R2dbcPgUrlParser.FAILOVER_URL_HEADER,
                "r2dbc:pool:postgresql://",
                "r2dbc:pool:postgresql:failover://",
                "r2dbcs:postgresql://",
                SSL_FAILOVER_URL_HEADER,
                "r2dbcs:pool:postgresql://",
                "r2dbcs:pool:postgresql:failover://"
            ),
            List.of("targetServerType=primary"),
            List.of("targetServerType=secondary"),
            Map.ofEntries(
                Map.entry("targetServerType", "primary"),
                Map.entry("hostRecheckTime", "2s"),
                Map.entry("connectTimeout", "1s")
            )
        );
    }

    /**
     * {@inheritDoc}
     * <p>
     * The connection pool is removed as well: the URL of a single host is used to create a connection with its own pool.
     */
    @Override
    String toSingleHostPrefix(final String prefix) {
        return removePool(prefix).replace(FAILOVER_PROTOCOL, "");
    }

    /**
     * {@inheritDoc}
     * <p>
     * SSL is kept; the connection pool is removed.
     */
    @Override
    String toCommonUrlPrefix(final String prefix) {
        return prefix.startsWith(SSL_SCHEME) ? SSL_FAILOVER_URL_HEADER : R2dbcPgUrlParser.FAILOVER_URL_HEADER;
    }

    @Override
    boolean allowsMultipleHosts(final String prefix) {
        return prefix.contains(FAILOVER_PROTOCOL);
    }

    @Override
    boolean allowsCredentials() {
        return true;
    }

    /**
     * {@inheritDoc}
     * <p>
     * R2DBC parses the URL as a URI and ignores the fragment.
     */
    @Override
    String fragmentStart() {
        return "#";
    }

    @Override
    String normalizeHost(final String hostWithPort) {
        return hostWithPort.contains(":") ? hostWithPort : hostWithPort + ":" + DEFAULT_PORT;
    }

    /**
     * Removes the connection pool from a supported URL.
     *
     * @param pgUrl the PostgreSQL R2DBC connection URL; must be valid and non-blank
     * @return the URL without the connection pool
     * @throws IllegalArgumentException if the URL is blank or has an unsupported format
     * @see R2dbcPgUrlParser#withoutConnectionPool(String)
     */
    String withoutConnectionPool(final String pgUrl) {
        if (!supports(Validators.notBlank(pgUrl, "pgUrl"))) {
            throw new IllegalArgumentException("pgUrl has invalid format");
        }
        return removePool(pgUrl);
    }

    private static String removePool(final String pgUrlOrPrefix) {
        return pgUrlOrPrefix.replaceFirst("^(r2dbcs?:)" + POOL_DRIVER, "$1");
    }
}
