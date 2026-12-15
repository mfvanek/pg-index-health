/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.jdbc;

import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.github.mfvanek.pg.connection.query.DbRow;
import org.jspecify.annotations.Nullable;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;

/**
 * An implementation of {@link DbRow} on top of a JDBC {@link ResultSet}.
 * <p>
 * It reads the row the given {@code ResultSet} is currently positioned on, so a single instance can be reused
 * while iterating over the {@code ResultSet}. {@link SQLException}s are rethrown as {@link PgSqlException}.
 * <p>
 * It also allows using standard extractors with Spring's {@code JdbcClient} or {@code JdbcTemplate}:
 * <pre>{@code
 * jdbcClient.sql(sql)
 *     .query((rs, rowNum) -> extractor.extractData(JdbcDbRow.of(rs)))
 *     .list();
 * }</pre>
 *
 * @author Ivan Vakhrushev
 * @see io.github.mfvanek.pg.connection.query.DbRowExtractor
 * @since 0.61.0
 */
public final class JdbcDbRow implements DbRow {

    private final ResultSet resultSet;

    private JdbcDbRow(final ResultSet resultSet) {
        this.resultSet = Objects.requireNonNull(resultSet, "resultSet cannot be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getString(final String columnName) {
        try {
            return Objects.requireNonNull(resultSet.getString(columnName), () -> nullValueMessage(columnName));
        } catch (SQLException e) {
            throw new PgSqlException(e);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long getLong(final String columnName) {
        try {
            return resultSet.getLong(columnName);
        } catch (SQLException e) {
            throw new PgSqlException(e);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getDouble(final String columnName) {
        try {
            return resultSet.getDouble(columnName);
        } catch (SQLException e) {
            throw new PgSqlException(e);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean getBoolean(final String columnName) {
        try {
            return resultSet.getBoolean(columnName);
        } catch (SQLException e) {
            throw new PgSqlException(e);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String[] getStringArray(final String columnName) {
        try {
            final Array array = Objects.requireNonNull(resultSet.getArray(columnName), () -> nullValueMessage(columnName));
            return (String[]) array.getArray();
        } catch (SQLException e) {
            throw new PgSqlException(e);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T> @Nullable T getObject(final String columnName, final Class<T> type) {
        try {
            return resultSet.getObject(columnName, type);
        } catch (SQLException e) {
            throw new PgSqlException(e);
        }
    }

    /**
     * Creates a {@code JdbcDbRow} reading the current row of the given {@code ResultSet}.
     *
     * @param resultSet the {@code ResultSet} to read; must not be null
     * @return {@code JdbcDbRow} instance
     */
    public static JdbcDbRow of(final ResultSet resultSet) {
        return new JdbcDbRow(resultSet);
    }

    private static String nullValueMessage(final String columnName) {
        return "Column " + columnName + " cannot be null";
    }
}
