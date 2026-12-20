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

import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.github.mfvanek.pg.connection.factory.PgConnectionValidators;
import io.github.mfvanek.pg.connection.host.PgHost;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.host.PgUrlParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;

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

    private static final Logger LOGGER = Logger.getLogger(PrimaryHostFinder.class.getName());
    private static final PrimaryHostDeterminer PRIMARY_HOST_DETERMINER = new PrimaryHostDeterminerImpl();

    private PrimaryHostFinder() {
        throw new UnsupportedOperationException();
    }

    /**
     * Finds the primary host among the hosts of the given connection string.
     * <p>
     * The hosts are checked one by one with a connection opened by {@code hostConnector}; the first primary host is returned.
     * The connection string of each host gets {@code targetServerType=primary}, so a driver may refuse to connect to a replica.
     * A host that fails with any runtime exception (e.g. it cannot be connected to or does not answer in time) is skipped.
     * <p>
     * The username and the password are required: the credentials of the connection string are not used.
     *
     * @param pgUrl         a connection string with several hosts; must be valid
     * @param userName      the name of the user to connect to each host; must not be null or blank
     * @param password      the password of the user; must not be null or blank
     * @param hostConnector opens a connection to a single host; must not be null
     * @return the primary host
     * @throws NullPointerException     if {@code userName}, {@code password} or {@code hostConnector} is null
     * @throws IllegalArgumentException if {@code userName} or {@code password} is blank
     * @throws NoSuchElementException   if none of the hosts is the primary; errors of the skipped hosts are suppressed in it
     */
    @SuppressWarnings("checkstyle:IllegalCatch")
    public static PgHost findPrimaryHost(final String pgUrl,
                                         final String userName,
                                         final String password,
                                         final HostConnector hostConnector) {
        PgConnectionValidators.userNameNotBlank(userName);
        PgConnectionValidators.passwordNotBlank(password);
        Objects.requireNonNull(hostConnector, "hostConnector cannot be null");
        final PgUrlParser parser = PgUrlParser.forUrl(pgUrl);
        final List<Map.Entry<String, String>> namesAndUrls = parser.extractNameWithPortAndUrlForEachHost(pgUrl);
        final List<RuntimeException> errors = new ArrayList<>();
        for (final Map.Entry<String, String> nameAndUrl : namesAndUrls) {
            final PgHost host = PgHostImpl.ofUrl(nameAndUrl.getValue());
            final String urlToPrimary = parser.withPrimaryTargetServerType(nameAndUrl.getValue());
            try {
                if (hostConnector.test(host, urlToPrimary, userName, password, PRIMARY_HOST_DETERMINER::isPrimary)) {
                    return host;
                }
            } catch (RuntimeException ex) {
                LOGGER.log(Level.WARNING, ex, () -> "Host " + nameAndUrl.getKey() + " is skipped: it cannot be connected to or is not the primary");
                errors.add(ex);
            }
        }
        final NoSuchElementException notFound = new NoSuchElementException("Primary host not found among " + namesAndUrls.stream()
            .map(Map.Entry::getKey)
            .toList());
        errors.forEach(notFound::addSuppressed);
        throw notFound;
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
         * @throws PgSqlException   if the host cannot be connected to
         * @throws RuntimeException any other error of the driver, e.g. a timeout; the host is skipped as well
         */
        boolean test(PgHost host, String pgUrl, String userName, String password, Predicate<PgConnection> check);
    }
}
