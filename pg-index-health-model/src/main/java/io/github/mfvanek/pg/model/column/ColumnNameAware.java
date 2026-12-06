/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.model.column;

import io.github.mfvanek.pg.model.table.TableNameAware;

/**
 * Allows getting column name, nullability and type.
 *
 * @author Ivan Vakhrushev
 * @see TableNameAware
 * @since 0.6.2
 */
public interface ColumnNameAware extends TableNameAware {

    /**
     * The field name for the column name.
     */
    String COLUMN_NAME_FIELD = "columnName";

    /**
     * The field name for the flag that indicates whether the column cannot contain null values.
     */
    String NOT_NULL_FIELD = "notNull";

    /**
     * The field name for the column.
     */
    String COLUMN_FIELD = "column";

    /**
     * The field name for the column type.
     */
    String COLUMN_TYPE_FIELD = "columnType";

    /**
     * Retrieves column name in the table.
     *
     * @return column name
     */
    String getColumnName();

    /**
     * Determines whether the column cannot accept null values.
     *
     * @return true if a column cannot accept null values
     */
    boolean isNotNull();

    /**
     * Determines whether the column can accept null values.
     *
     * @return true if a column can accept null values
     */
    default boolean isNullable() {
        return !isNotNull();
    }

    /**
     * Retrieves column type in the table.
     *
     * @return column type
     */
    String getColumnType();
}
