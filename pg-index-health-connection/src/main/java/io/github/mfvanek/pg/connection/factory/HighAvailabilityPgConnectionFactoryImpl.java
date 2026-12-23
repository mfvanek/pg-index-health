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

import io.github.mfvanek.pg.connection.HighAvailabilityPgConnection;
import io.github.mfvanek.pg.connection.HighAvailabilityPgConnectionImpl;
import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.PrimaryHostDeterminer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Implementation of {@code HighAvailabilityPgConnectionFactory} for creating connections to
 * high-availability PostgreSQL clusters. This implementation ensures connections to both
 * the primary host and all replicas within the cluster.
 */
public class HighAvailabilityPgConnectionFactoryImpl implements HighAvailabilityPgConnectionFactory {

    private static final Logger LOGGER = Logger.getLogger(HighAvailabilityPgConnectionFactoryImpl.class.getName());

    private final PgConnectionFactory pgConnectionFactory;
    private final PrimaryHostDeterminer primaryHostDeterminer;

    /**
     * Constructs a new instance of {@code HighAvailabilityPgConnectionFactoryImpl}.
     *
     * @param pgConnectionFactory the {@code PgConnectionFactory} used for establishing connections to PostgreSQL
     *                            databases; must not be null
     * @param primaryHostDeterminer the {@code PrimaryHostDeterminer} to identify the primary host in a PostgreSQL
     *                              cluster; must not be null
     * @throws NullPointerException if {@code pgConnectionFactory} or {@code primaryHostDeterminer} is null
     */
    public HighAvailabilityPgConnectionFactoryImpl(final PgConnectionFactory pgConnectionFactory,
                                                   final PrimaryHostDeterminer primaryHostDeterminer) {
        this.pgConnectionFactory = Objects.requireNonNull(pgConnectionFactory);
        this.primaryHostDeterminer = Objects.requireNonNull(primaryHostDeterminer);
    }

    /**
     * {@inheritDoc}
     *
     * @throws NoSuchElementException if none of the hosts is the primary; errors of the skipped hosts are suppressed in it
     */
    @Override
    @SuppressWarnings("checkstyle:IllegalCatch")
    public HighAvailabilityPgConnection of(final ConnectionCredentials credentials) {
        Objects.requireNonNull(credentials, "credentials cannot be null");
        final Map<String, PgConnection> connectionsToAllHostsInCluster = new LinkedHashMap<>();
        try {
            for (final Map.Entry<String, String> host : credentials.getNameWithPortAndUrlForEachHost()) {
                connectionsToAllHostsInCluster.computeIfAbsent(host.getKey(),
                    h -> pgConnectionFactory.forUrl(host.getValue(), credentials.getUserName(), credentials.getPassword()));
            }
            final PgConnection connectionToPrimary = findConnectionToPrimary(connectionsToAllHostsInCluster);
            return HighAvailabilityPgConnectionImpl.of(connectionToPrimary, connectionsToAllHostsInCluster.values());
        } catch (RuntimeException ex) {
            connectionsToAllHostsInCluster.values().forEach(c -> closeAfterError(c, ex));
            throw ex;
        }
    }

    @SuppressWarnings("checkstyle:IllegalCatch")
    private static void closeAfterError(final PgConnection connection, final RuntimeException error) {
        try {
            connection.close();
        } catch (RuntimeException ex) {
            error.addSuppressed(ex);
        }
    }

    @SuppressWarnings("checkstyle:IllegalCatch")
    private PgConnection findConnectionToPrimary(final Map<String, PgConnection> connectionsToAllHostsInCluster) {
        final List<RuntimeException> errors = new ArrayList<>();
        for (final Map.Entry<String, PgConnection> host : connectionsToAllHostsInCluster.entrySet()) {
            try {
                if (primaryHostDeterminer.isPrimary(host.getValue())) {
                    return host.getValue();
                }
            } catch (RuntimeException ex) {
                LOGGER.log(Level.WARNING, ex, () -> "Host " + host.getKey() + " is skipped while looking for the primary: its role cannot be determined");
                errors.add(ex);
            }
        }
        final NoSuchElementException notFound = new NoSuchElementException("Connection to primary host not found in " + connectionsToAllHostsInCluster);
        errors.forEach(notFound::addSuppressed);
        throw notFound;
    }
}
