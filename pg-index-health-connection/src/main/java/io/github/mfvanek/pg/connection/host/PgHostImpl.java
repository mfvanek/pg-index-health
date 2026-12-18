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

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * An immutable standard implementation of {@code PgHost} interface.
 *
 * @author Ivan Vakhrushev
 * @see PgHost
 */
public final class PgHostImpl implements PgHost {

    private final String pgUrl;
    private final String hostName;
    private final int port;
    private final boolean maybePrimary;
    private final String pgUrlMasked;

    private PgHostImpl(final String pgUrl,
                       final String hostName,
                       final int port,
                       final boolean maybePrimary,
                       final String pgUrlMasked) {
        this.pgUrl = pgUrl;
        this.hostName = hostName;
        this.port = PgUrlValidators.portInAcceptableRange(port);
        this.maybePrimary = maybePrimary;
        this.pgUrlMasked = pgUrlMasked;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getPgUrl() {
        return pgUrl;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return hostName;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getPort() {
        return port;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean canBePrimary() {
        return maybePrimary;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }

        // Ignoring Liskov substitution principle
        if (!(other instanceof final PgHostImpl that)) {
            return false;
        }

        return port == that.port && Objects.equals(hostName, that.hostName);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return Objects.hash(hostName, port);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        return PgHostImpl.class.getSimpleName() + '{' +
            "pgUrl='" + pgUrlMasked + '\'' +
            ", hostName=" + hostName +
            ", port=" + port +
            ", maybePrimary=" + maybePrimary +
            '}';
    }

    /**
     * Constructs a {@code PgHost} object from given connection string.
     *
     * @param pgUrl connection string to a database with a single host in JDBC or R2DBC format
     * @return {@code PgHost}
     * @see JdbcPgUrlParser
     * @see R2dbcPgUrlParser
     */
    public static PgHost ofUrl(final String pgUrl) {
        final PgUrlParser pgUrlParser = PgUrlParser.forUrl(pgUrl);
        final List<Map.Entry<String, Integer>> extractHostNames = pgUrlParser.extractHostNames(pgUrl);
        if (extractHostNames.size() > 1) {
            throw new IllegalArgumentException("pgUrl couldn't contain multiple hosts");
        }

        final Map.Entry<String, Integer> host = extractHostNames.get(0);
        final boolean maybePrimary = !pgUrlParser.isReplicaUrl(pgUrl);
        final String pgUrlMasked = pgUrlParser.maskCredentials(pgUrl);
        return new PgHostImpl(pgUrl, host.getKey(), host.getValue(), maybePrimary, pgUrlMasked);
    }
}
