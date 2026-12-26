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
 * A driver-agnostic mapper from a single row of a query result to a domain model.
 *
 * @param <T> any type represents an object in a database
 * @author Ivan Vakhrushev
 * @see DbRow
 * @since 0.61.0
 */
@FunctionalInterface
public interface DbRowExtractor<T> {

    /**
     * Converts the given row to an arbitrary domain model.
     *
     * @param row the current row of a query result; must not be null; valid only during this call
     * @return an arbitrary result object; must not be null
     */
    T extractData(DbRow row);
}
