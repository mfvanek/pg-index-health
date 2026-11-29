/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.checks.host;

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.core.checks.common.Diagnostic;
import io.github.mfvanek.pg.core.checks.extractors.ColumnExtractor;
import io.github.mfvanek.pg.model.column.Column;

/**
 * Check for columns of the {@code boolean} type that allow {@code null} values on a specific host.
 * <p>
 * A nullable boolean is a three-state flag, which is usually an oversight:
 * conditions like {@code where not is_active} silently skip rows with {@code null},
 * and in applications such a column is mapped to a nullable wrapper type that can cause a {@code NullPointerException} on unboxing.
 * Such columns should be declared as {@code not null} (usually with a default value).
 *
 * @author Ivan Vakhrushev
 * @since 0.60.0
 */
public class ColumnsWithNullableBooleanCheckOnHost extends AbstractCheckOnHost<Column> {

    /**
     * Constructs a new instance of {@code ColumnsWithNullableBooleanCheckOnHost}.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     */
    public ColumnsWithNullableBooleanCheckOnHost(final PgConnection pgConnection) {
        super(Column.class, pgConnection, Diagnostic.COLUMNS_WITH_NULLABLE_BOOLEAN, ColumnExtractor.of());
    }
}
