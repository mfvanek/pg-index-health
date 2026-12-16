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

/**
 * A style of positional bind markers that replace named parameters when an {@link SqlQuery} is rendered for a driver.
 *
 * @author Ivan Vakhrushev
 * @see SqlQuery#render(BindMarkers)
 * @since 0.61.0
 */
public enum BindMarkers {

    /**
     * A question mark for every parameter, as JDBC expects: {@code where a = ? and b = ?}.
     */
    QUESTION_MARK,

    /**
     * A dollar sign followed by the 1-based number of the parameter, as PostgreSQL itself expects: {@code where a = $1 and b = $2}.
     */
    DOLLAR_NUMBERED;

    /**
     * Returns the bind marker for the parameter with the given number.
     *
     * @param number the 1-based number of the parameter occurrence in the query
     * @return the bind marker
     */
    String markerFor(final int number) {
        return this == QUESTION_MARK ? "?" : "$" + number;
    }
}
