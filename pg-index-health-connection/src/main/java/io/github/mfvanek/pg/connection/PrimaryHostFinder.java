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

import io.github.mfvanek.pg.connection.factory.ConnectionCredentials;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Finds the primary host among the hosts of a connection string with several hosts
 * (e.g. {@code jdbc:postgresql://host-1:5432,host-2:5432/db?targetServerType=primary}).
 * <p>
 * The database driver is hidden behind {@link HostConnector}: it opens a short-lived connection to a single host.
 *
 * @author Ivan Vakhrushev
 * @see PrimaryHostDeterminer
 * @since 0.61.0
 */
public final class PrimaryHostFinder {

    private static final PrimaryHostDeterminer PRIMARY_HOST_DETERMINER = new PrimaryHostDeterminerImpl();

    private PrimaryHostFinder() {
        throw new UnsupportedOperationException();
    }

    /**
     * Finds the primary host among the hosts of the given connection string.
     * <p>
     * The hosts are checked one by one with a connection opened by {@code hostConnector}; the first primary host is returned.
     *
     * @param pgUrl         a connection string with several hosts; must be valid
     * @param userName      the name of the user to connect to each host; must not be null
     * @param password      the password of the user; must not be null
     * @param hostConnector opens a connection to a single host; must not be null
     * @return the primary host
     * @throws IllegalArgumentException if {@code userName} or {@code password} is not given
     * @throws NoSuchElementException   if none of the hosts is the primary
     */
    public static PgHost findPrimaryHost(final String pgUrl,
                                         @Nullable final String userName,
                                         @Nullable final String password,
                                         final HostConnector hostConnector) {
        Objects.requireNonNull(hostConnector, "hostConnector cannot be null");
        if (userName == null || password == null) {
            throw new IllegalArgumentException("userName and password are required for a connection string with several hosts");
        }
        final List<Map.Entry<String, String>> namesAndUrls = ConnectionCredentials.ofUrl(pgUrl, userName, password).getNameWithPortAndUrlForEachHost();
        for (final Map.Entry<String, String> nameAndUrl : namesAndUrls) {
            final PgHost host = PgHostImpl.ofUrl(nameAndUrl.getValue());
            if (hostConnector.test(host, nameAndUrl.getValue(), userName, password, PRIMARY_HOST_DETERMINER::isPrimary)) {
                return host;
            }
        }
        throw new NoSuchElementException("Primary host not found among " + namesAndUrls.stream()
            .map(Map.Entry::getKey)
            .toList());
    }

    /**
     * Checks that the given connection is established with the primary host.
     *
     * @param pgConnection the connection to check; must not be null
     * @return the given connection
     * @throws IllegalStateException if the connection is not established with the primary host
     */
    public static PgConnection requirePrimary(final PgConnection pgConnection) {
        if (!PRIMARY_HOST_DETERMINER.isPrimary(pgConnection)) {
            throw new IllegalStateException("pgConnection does not connect to the primary host " + pgConnection.getHost().getName() +
                ':' + pgConnection.getHost().getPort());
        }
        return pgConnection;
    }

    /**
     * Opens a short-lived connection to a single host, applies the check to it and closes the connection.
     *
     * @since 0.61.0
     */
    @FunctionalInterface
    public interface HostConnector {

        /**
         * Applies the check to a connection to the given host.
         *
         * @param host     the host to connect to
         * @param pgUrl    the connection string to the host
         * @param userName the name of the user
         * @param password the password of the user
         * @param check    the check to apply to the connection
         * @return the result of the check
         */
        boolean test(PgHost host, String pgUrl, String userName, String password, Predicate<PgConnection> check);
    }
}
