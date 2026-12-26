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

import org.jspecify.annotations.Nullable;

/**
 * A driver-agnostic view of the current row of a query result.
 * <p>
 * A row is valid only inside the {@link DbRowExtractor#extractData(DbRow)} call it is passed to:
 * do not keep a reference to it and do not use it after the call returns.
 * Values are read only by column name; use column aliases in queries to give every selected value a name.
 * <p>
 * For primitive values, SQL {@code NULL} is read the same way JDBC does: as {@code 0}, {@code 0.0} or {@code false}.
 * <p>
 * Conversions between types depend on the driver (e.g. only JDBC reads {@code text} as a {@code long} and {@code integer} as a {@code boolean}).
 * To get the same result with every driver, cast the value in the query: {@code value::bigint}, {@code value::boolean}, {@code value::text[]}.
 * <p>
 * The exception for an unknown column or for a value that cannot be read also depends on the driver
 * (e.g. for an unknown column it is {@code PgSqlException} with JDBC and {@code NoSuchElementException} with R2DBC).
 *
 * @author Ivan Vakhrushev
 * @see DbRowExtractor
 * @since 0.61.0
 */
public interface DbRow {

    /**
     * Retrieves the value of the given column as a string.
     *
     * @param columnName the name of the column; must not be null
     * @return the column value; never null
     * @throws NullPointerException if the column value is SQL {@code NULL}
     */
    String getString(String columnName);

    /**
     * Retrieves the value of the given column as a {@code long}.
     *
     * @param columnName the name of the column; must not be null
     * @return the column value; {@code 0} if the value is SQL {@code NULL}
     */
    long getLong(String columnName);

    /**
     * Retrieves the value of the given column as a {@code double}.
     *
     * @param columnName the name of the column; must not be null
     * @return the column value; {@code 0.0} if the value is SQL {@code NULL}
     */
    double getDouble(String columnName);

    /**
     * Retrieves the value of the given column as a {@code boolean}.
     *
     * @param columnName the name of the column; must not be null
     * @return the column value; {@code false} if the value is SQL {@code NULL}
     */
    boolean getBoolean(String columnName);

    /**
     * Retrieves the value of the given column of the {@code text[]} type as an array of strings.
     * <p>
     * Cast an array of another type in the query (e.g. {@code conkey::text[]}): the result of reading it as is depends on the driver.
     *
     * @param columnName the name of the column; must not be null
     * @return the column value; never null
     * @throws NullPointerException if the column value is SQL {@code NULL}
     */
    String[] getStringArray(String columnName);

    /**
     * Retrieves the value of the given column converted to the requested type (e.g. {@code java.time.OffsetDateTime}).
     *
     * @param columnName the name of the column; must not be null
     * @param type       the class representing the requested type; must not be null
     * @param <T>        the requested type
     * @return the column value; {@code null} if the value is SQL {@code NULL}
     */
    <T> @Nullable T getObject(String columnName, Class<T> type);
}
