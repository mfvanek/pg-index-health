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

import io.github.mfvanek.pg.connection.host.PgUrlParser;
import io.github.mfvanek.pg.model.validation.Validators;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * Utility class providing validation methods for PostgreSQL connection parameters.
 * This class includes methods for validating PostgreSQL URLs, usernames, passwords,
 * hostnames, ports, and ensuring connections meet specific requirements.
 */
public final class PgConnectionValidators {

    private PgConnectionValidators() {
        throw new UnsupportedOperationException();
    }

    /**
     * Validates that a username is not blank.
     *
     * @param userName the username to validate; must not be null or blank
     * @return the validated username
     * @throws IllegalArgumentException if the username is blank
     */
    public static String userNameNotBlank(final String userName) {
        Validators.notBlank(userName, "userName");
        return userName;
    }

    /**
     * Validates that a password is not blank.
     *
     * @param password the password to validate; must not be null or blank
     * @return the validated password
     * @throws IllegalArgumentException if the password is blank
     */
    public static String passwordNotBlank(final String password) {
        Validators.notBlank(password, "password");
        return password;
    }

    /**
     * Validates that a timeout is positive.
     *
     * @param timeout the timeout to validate; must not be null
     * @return the validated timeout
     * @throws IllegalArgumentException if the timeout is zero or negative
     * @since 0.61.0
     */
    public static Duration timeoutIsPositive(final Duration timeout) {
        Objects.requireNonNull(timeout, "timeout cannot be null");
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("timeout must be positive");
        }
        return timeout;
    }

    /**
     * Validates that a list of PostgreSQL connection URLs is not empty and that all URLs are valid and have the same format.
     * <p>
     * The parser is chosen by the first URL; all other URLs must be supported by the same parser.
     *
     * @param connectionUrls the list of connection URLs; must not be null or empty
     * @return the parser that supports all the URLs
     * @throws IllegalArgumentException if the list is empty, any URL is invalid or the URLs have different formats
     */
    static PgUrlParser connectionUrlsNotEmptyAndValid(final List<String> connectionUrls) {
        Objects.requireNonNull(connectionUrls, "connectionUrls");
        if (connectionUrls.isEmpty()) {
            throw new IllegalArgumentException("connectionUrls have to contain at least one url");
        }
        final PgUrlParser pgUrlParser = PgUrlParser.forUrl(connectionUrls.get(0));
        for (int i = 1; i < connectionUrls.size(); ++i) {
            if (!pgUrlParser.supports(connectionUrls.get(i))) {
                throw new IllegalArgumentException("connectionUrl has invalid format");
            }
        }
        return pgUrlParser;
    }
}
