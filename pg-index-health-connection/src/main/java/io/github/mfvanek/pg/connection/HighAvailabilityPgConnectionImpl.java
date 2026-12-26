/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection;

import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Implementation of a connection to a high-availability cluster (with a set of primary host and replicas).
 *
 * @author Ivan Vakhrushev
 * @author Alexey Antipin
 * @see HighAvailabilityPgConnection
 */
public final class HighAvailabilityPgConnectionImpl implements HighAvailabilityPgConnection {

    private static final Logger LOGGER = Logger.getLogger(HighAvailabilityPgConnectionImpl.class.getName());
    private static final long DEFAULT_PRIMARY_REFRESH_INTERVAL_MILLISECONDS = 30_000L;

    private final AtomicReference<PgConnection> cachedConnectionToPrimary;
    private final ScheduledExecutorService executorService;
    private final Set<PgConnection> connectionsToAllHostsInCluster;
    // Connections to the same host are equal, but each of them may own a pool, so here they are compared by identity
    private final Set<PgConnection> connectionsToClose = Collections.newSetFromMap(new IdentityHashMap<>());
    private final PrimaryHostDeterminer primaryHostDeterminer;

    private HighAvailabilityPgConnectionImpl(final PgConnection connectionToPrimary,
                                             final Collection<PgConnection> connectionsToAllHostsInCluster,
                                             final PrimaryHostDeterminer primaryHostDeterminer) {
        this.primaryHostDeterminer = Objects.requireNonNull(primaryHostDeterminer);
        Objects.requireNonNull(connectionToPrimary, "connectionToPrimary");
        final Set<PgConnection> defensiveCopy = Set.copyOf(Objects.requireNonNull(connectionsToAllHostsInCluster, "connectionsToAllHostsInCluster"));
        shouldContainsConnectionToPrimary(connectionToPrimary, defensiveCopy);
        this.executorService = Executors.newSingleThreadScheduledExecutor(HighAvailabilityPgConnectionImpl::newPrimaryUpdaterThread);
        this.cachedConnectionToPrimary = new AtomicReference<>(connectionToPrimary);
        this.connectionsToAllHostsInCluster = defensiveCopy;
        this.connectionsToClose.addAll(connectionsToAllHostsInCluster);
        this.connectionsToClose.add(connectionToPrimary);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @SuppressWarnings("NullAway")
    public PgConnection getConnectionToPrimary() {
        return cachedConnectionToPrimary.get(); // always not null
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<PgConnection> getConnectionsToAllHostsInCluster() {
        return connectionsToAllHostsInCluster;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void close() {
        executorService.shutdownNow();
        connectionsToClose.forEach(HighAvailabilityPgConnectionImpl::closeConnection);
    }

    /**
     * Constructs a {@code HighAvailabilityPgConnection} object with the given {@code PgConnection}.
     *
     * @param connectionToPrimary connection to the primary host in the single-node cluster
     * @return {@code HighAvailabilityPgConnection}
     */
    public static HighAvailabilityPgConnection of(final PgConnection connectionToPrimary) {
        return of(connectionToPrimary, Set.of(connectionToPrimary));
    }

    /**
     * Constructs a {@code HighAvailabilityPgConnection} object with the given connections to primary and replicas.
     *
     * @param connectionToPrimary            connection to the primary host in the cluster
     * @param connectionsToAllHostsInCluster connections to all replicas in the cluster
     * @return {@code HighAvailabilityPgConnection}
     */
    public static HighAvailabilityPgConnection of(final PgConnection connectionToPrimary,
                                                  final Collection<PgConnection> connectionsToAllHostsInCluster) {
        return of(connectionToPrimary, connectionsToAllHostsInCluster, DEFAULT_PRIMARY_REFRESH_INTERVAL_MILLISECONDS);
    }

    /**
     * Constructs a {@code HighAvailabilityPgConnection} object with the given connections to primary and replicas and a refresh interval.
     *
     * @param connectionToPrimary                connection to the primary host in the cluster
     * @param connectionsToAllHostsInCluster     connections to all replicas in the cluster
     * @param primaryRefreshIntervalMilliseconds time interval in milliseconds to refresh the connection to the primary host
     * @return {@code HighAvailabilityPgConnection}
     */
    public static HighAvailabilityPgConnection of(final PgConnection connectionToPrimary,
                                                  final Collection<PgConnection> connectionsToAllHostsInCluster,
                                                  final long primaryRefreshIntervalMilliseconds) {
        final PrimaryHostDeterminer primaryHostDeterminer = new PrimaryHostDeterminerImpl();
        final HighAvailabilityPgConnectionImpl highAvailabilityPgConnection = new HighAvailabilityPgConnectionImpl(connectionToPrimary, connectionsToAllHostsInCluster, primaryHostDeterminer);
        highAvailabilityPgConnection.startPrimaryUpdater(primaryRefreshIntervalMilliseconds);
        return highAvailabilityPgConnection;
    }

    private static Thread newPrimaryUpdaterThread(final Runnable task) {
        final Thread thread = new Thread(task, "pg-index-health-primary-updater");
        // A connection that is not closed must not prevent the JVM from exiting
        thread.setDaemon(true);
        return thread;
    }

    private void startPrimaryUpdater(final long primaryRefreshIntervalMilliseconds) {
        if (this.getConnectionsToAllHostsInCluster().size() >= 2) {
            executorService.scheduleWithFixedDelay(this::updateConnectionToPrimary, primaryRefreshIntervalMilliseconds, primaryRefreshIntervalMilliseconds, TimeUnit.MILLISECONDS);
        } else {
            LOGGER.fine("Single node. There's no point to monitor primary node.");
        }
    }

    @SuppressWarnings("checkstyle:IllegalCatch")
    private void updateConnectionToPrimary() {
        for (final PgConnection pgConnection : connectionsToAllHostsInCluster) {
            if (executorService.isShutdown()) {
                return;
            }
            try {
                if (primaryHostDeterminer.isPrimary(pgConnection)) {
                    cachedConnectionToPrimary.set(pgConnection);
                    // Log the host, not its URL: a URL may contain a password, and PgHost.toString() masks it
                    LOGGER.fine(() -> "Current primary is " + pgConnection.getHost());
                }
            } catch (Exception e) {
                // close() interrupts the check and closes the connections, so an error after it is expected
                if (!executorService.isShutdown()) {
                    LOGGER.log(Level.WARNING, e, () -> "Exception during primary detection for host " + pgConnection.getHost());
                }
            }
        }
    }

    @SuppressWarnings("checkstyle:IllegalCatch")
    private static void closeConnection(final PgConnection pgConnection) {
        try {
            pgConnection.close();
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, e, () -> "Cannot close the connection to host " + pgConnection.getHost());
        }
    }

    private static void shouldContainsConnectionToPrimary(final PgConnection connectionToPrimary,
                                                          final Set<PgConnection> connectionsToAllHostsInCluster) {
        if (!connectionsToAllHostsInCluster.contains(connectionToPrimary)) {
            throw new IllegalArgumentException("connectionsToAllHostsInCluster have to contain a connection to the primary");
        }
    }
}
