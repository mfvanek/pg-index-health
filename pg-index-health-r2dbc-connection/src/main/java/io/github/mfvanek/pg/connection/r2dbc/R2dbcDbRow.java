/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.r2dbc;

import io.github.mfvanek.pg.connection.query.DbRow;
import io.r2dbc.spi.Readable;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

/**
 * An implementation of {@link DbRow} on top of an R2DBC {@link Readable} (usually a {@link io.r2dbc.spi.Row}).
 * <p>
 * Values are read the same way the JDBC implementation reads them:
 * <ul>
 *     <li>any numeric PostgreSQL type and {@code oid} can be read with {@link #getLong(String)} and {@link #getDouble(String)};</li>
 *     <li>SQL {@code NULL} of primitive values is read as {@code 0}, {@code 0.0} or {@code false};</li>
 *     <li>{@link OffsetDateTime} values have the {@link ZoneOffset#UTC} offset regardless of the time zone of the session.</li>
 * </ul>
 * <p>
 * It also allows using standard extractors with Spring's {@code DatabaseClient}:
 * <pre>{@code
 * databaseClient.sql(sql)
 *     .map(row -> extractor.extractData(R2dbcDbRow.of(row)))
 *     .all();
 * }</pre>
 *
 * @author Ivan Vakhrushev
 * @see io.github.mfvanek.pg.connection.query.DbRowExtractor
 * @since 0.61.0
 */
public final class R2dbcDbRow implements DbRow {

    private final Readable row;

    private R2dbcDbRow(final Readable row) {
        this.row = Objects.requireNonNull(row, "row cannot be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getString(final String columnName) {
        return Objects.requireNonNull(row.get(columnName, String.class), () -> nullValueMessage(columnName));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long getLong(final String columnName) {
        // Not Number: the driver would read oid as an Integer, and a value above Integer.MAX_VALUE would become negative
        final Long value = row.get(columnName, Long.class);
        return value == null ? 0L : value;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getDouble(final String columnName) {
        final Double value = row.get(columnName, Double.class);
        return value == null ? 0.0 : value;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean getBoolean(final String columnName) {
        return Boolean.TRUE.equals(row.get(columnName, Boolean.class));
    }

    /**
     * {@inheritDoc}
     * <p>
     * The driver reads {@code int2vector} and {@code oidvector} values (e.g. {@code pg_index.indkey}) as an empty array: cast them to {@code text[]}.
     */
    @Override
    public String[] getStringArray(final String columnName) {
        return Objects.requireNonNull(row.get(columnName, String[].class), () -> nullValueMessage(columnName));
    }

    /**
     * {@inheritDoc}
     * <p>
     * An {@link OffsetDateTime} value is converted to the {@link ZoneOffset#UTC} offset, as the JDBC driver returns it.
     * The timestamps {@code infinity} and {@code -infinity} are read as {@link OffsetDateTime#MAX} and {@link OffsetDateTime#MIN}, also as in JDBC.
     */
    @Override
    public <T> @Nullable T getObject(final String columnName, final Class<T> type) {
        final T value = row.get(columnName, type);
        // MAX and MIN are out of range with any other offset
        if (value instanceof final OffsetDateTime dateTime && !OffsetDateTime.MAX.equals(dateTime) && !OffsetDateTime.MIN.equals(dateTime)) {
            return type.cast(dateTime.withOffsetSameInstant(ZoneOffset.UTC));
        }
        return value;
    }

    /**
     * Creates a {@code R2dbcDbRow} reading the given R2DBC row.
     *
     * @param row the {@code Readable} (usually a {@link io.r2dbc.spi.Row}) to read; must not be null
     * @return {@code R2dbcDbRow} instance
     */
    public static R2dbcDbRow of(final Readable row) {
        return new R2dbcDbRow(row);
    }

    private static String nullValueMessage(final String columnName) {
        return "Column " + columnName + " cannot be null";
    }
}
