/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.query;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Splits an SQL query with named parameters (e.g. {@code :schema_name_param}) into text segments and parameter names.
 * <p>
 * Named parameters inside string literals, quoted identifiers, comments and array slices are not recognized;
 * a type cast ({@code ::}) is not a parameter either.
 */
final class NamedParametersParser {

    private static final String DOUBLE_COLON = "::";

    private NamedParametersParser() {
        throw new UnsupportedOperationException();
    }

    /**
     * Parses the given SQL query.
     *
     * @param sql the SQL query with named parameters; must not be null
     * @return the parsed query
     */
    static ParsedQuery parse(final String sql) {
        final List<String> textSegments = new ArrayList<>();
        final List<String> parameterNames = new ArrayList<>();
        final StringBuilder currentSegment = new StringBuilder(sql.length());
        int position = 0;
        while (position < sql.length()) {
            position = processNext(sql, position, currentSegment, textSegments, parameterNames);
        }
        textSegments.add(currentSegment.toString());
        return new ParsedQuery(List.copyOf(textSegments), List.copyOf(parameterNames));
    }

    /**
     * Processes the next token of the query starting at the given position.
     *
     * @return the position right after the processed token
     */
    private static int processNext(final String sql,
                                   final int position,
                                   final StringBuilder currentSegment,
                                   final Collection<String> textSegments,
                                   final Collection<String> parameterNames) {
        for (final VerbatimRegion region : VerbatimRegion.values()) {
            if (region.startsAt(sql, position)) {
                final int end = region.findEnd(sql, position);
                currentSegment.append(sql, position, end);
                return end;
            }
        }
        if (sql.startsWith(DOUBLE_COLON, position)) { // type cast: the second ':' must not start a parameter
            currentSegment.append(DOUBLE_COLON);
            return position + DOUBLE_COLON.length();
        }
        if (isNamedParameterStart(sql, position)) {
            final int end = skipIdentifier(sql, position + 1);
            textSegments.add(currentSegment.toString());
            currentSegment.setLength(0);
            parameterNames.add(sql.substring(position + 1, end));
            return end;
        }
        currentSegment.append(sql.charAt(position));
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
     * The result of parsing: {@code textSegments} contains exactly one element more than {@code parameterNames},
     * and the query is {@code textSegments[0] + param[0] + textSegments[1] + ... + param[n-1] + textSegments[n]}.
     *
     * @param textSegments   the text between parameters
     * @param parameterNames the names of parameters in order of occurrence
     */
    record ParsedQuery(List<String> textSegments, List<String> parameterNames) {
    }

    /**
     * Parts of the query that are copied as is: named parameters inside them are not recognized.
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
