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

import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Helpers for parts of a PostgreSQL URL.
 */
final class PgUrlParts {

    static final String TARGET_SERVER_TYPE = "targetServerType=";
    static final String PRIMARY_SERVER_TYPE = TARGET_SERVER_TYPE + "primary";

    private PgUrlParts() {
        throw new UnsupportedOperationException();
    }

    /**
     * Finds the first occurrence of the given delimiters.
     *
     * @param value      a string to search in
     * @param fromIndex  the index to start the search from
     * @param delimiters characters that end the part
     * @return the index of the first delimiter or the length of the string if there is no delimiter
     */
    static int findEndOfPart(final String value, final int fromIndex, final String delimiters) {
        for (int i = fromIndex; i < value.length(); ++i) {
            if (delimiters.indexOf(value.charAt(i)) != -1) {
                return i;
            }
        }
        return value.length();
    }

    /**
     * Sets the primary as the target server type in the part of a URL after the hosts.
     * Any other {@code targetServerType} parameter is removed.
     *
     * @param dbNameWithParams the part of a URL after the hosts: the database name, parameters and a fragment; may be empty
     * @param fragmentStart    the characters that start a fragment; may be empty
     * @return the part of a URL with {@code targetServerType=primary} as the last parameter
     */
    static String withPrimary(final String dbNameWithParams, final String fragmentStart) {
        final int fragmentIndex = findEndOfPart(dbNameWithParams, 0, fragmentStart);
        final String dbNameWithQuery = dbNameWithParams.substring(0, fragmentIndex);
        final int queryIndex = findEndOfPart(dbNameWithQuery, 0, "?");
        final String query = queryIndex == dbNameWithQuery.length() ? "" : dbNameWithQuery.substring(queryIndex + 1);
        final String params = Stream.concat(
                Arrays.stream(query.split("&")).filter(p -> !p.isEmpty() && !p.startsWith(TARGET_SERVER_TYPE)),
                Stream.of(PRIMARY_SERVER_TYPE))
            .collect(Collectors.joining("&"));
        return dbNameWithQuery.substring(0, queryIndex) + '?' + params + dbNameWithParams.substring(fragmentIndex);
    }
}
