/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.utils;

import io.github.mfvanek.pg.model.validation.Validators;

/**
 * Utility class for parsing SQL queries containing named parameters and replacing
 * them with positional placeholders (e.g., '?').
 */
public final class NamedParametersParser {

    private static final String DOUBLE_COLON = "::";

    private NamedParametersParser() {
        throw new UnsupportedOperationException();
    }

    /**
     * Parses the given SQL query, replacing named parameters with positional parameters.
     *
     * @param originalSqlQuery the original SQL query containing named parameters
     * @return the SQL query with named parameters replaced by positional parameters
     */
    public static String parse(final String originalSqlQuery) {
        final String sql = Validators.notBlank(originalSqlQuery, "originalSqlQuery");
        final StringBuilder resultQuery = new StringBuilder(sql.length());
        int position = 0;
        while (position < sql.length()) {
            position = processNext(sql, position, resultQuery);
        }
        return resultQuery.toString();
    }

    /**
     * Copies the next token of the query starting at the given position to the result.
     *
     * @return the position right after the processed token
     */
    private static int processNext(final String sql, final int position, final StringBuilder resultQuery) {
        for (final VerbatimRegion region : VerbatimRegion.values()) {
            if (region.startsAt(sql, position)) {
                final int end = region.findEnd(sql, position);
                resultQuery.append(sql, position, end);
                return end;
            }
        }
        if (sql.startsWith(DOUBLE_COLON, position)) { // type cast: the second ':' must not start a parameter
            resultQuery.append(DOUBLE_COLON);
            return position + DOUBLE_COLON.length();
        }
        if (isNamedParameterStart(sql, position)) {
            resultQuery.append('?'); // replace the parameter with a question mark
            return skipIdentifier(sql, position + 1);
        }
        resultQuery.append(sql.charAt(position));
        return position + 1;
    }

    private static boolean isNamedParameterStart(final String sql, final int position) {
        final int nextPosition = position + 1;
        return sql.charAt(position) == ':' && nextPosition < sql.length() && Character.isJavaIdentifierStart(sql.charAt(nextPosition));
    }

    private static int skipIdentifier(final String sql, final int start) {
        int end = start;
        while (end < sql.length() && Character.isJavaIdentifierPart(sql.charAt(end))) {
            ++end;
        }
        return end;
    }

    /**
     * Parts of the query that are copied as is: named parameters inside them are not replaced.
     * An unterminated region lasts until the end of the query.
     */
    private enum VerbatimRegion {

        SINGLE_QUOTES("'", "'"),
        DOUBLE_QUOTES("\"", "\""),
        LINE_COMMENT("--", "\n"),
        BLOCK_COMMENT("/*", "*/"),
        SQUARE_BRACKETS("[", "]");

        private final String opening;
        private final String closing;

        VerbatimRegion(final String opening, final String closing) {
            this.opening = opening;
            this.closing = closing;
        }

        boolean startsAt(final String sql, final int position) {
            return sql.startsWith(opening, position);
        }

        int findEnd(final String sql, final int start) {
            final int closingIndex = sql.indexOf(closing, start + opening.length());
            return closingIndex == -1 ? sql.length() : closingIndex + closing.length();
        }
    }
}
