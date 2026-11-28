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
 * Check for single-column primary keys of {@code smallint} or {@code integer} type with generated values on a specific host.
 * <p>
 * The values are considered generated if the column is an identity column
 * or its default value is taken from a sequence (e.g. {@code serial} or {@code nextval('seq')}).
 * Such primary keys should use {@code bigint} instead: when the range of the type is exhausted,
 * inserts into the table stop working, and migrating a large table to {@code bigint} later is expensive.
 *
 * @author Ivan Vakhrushev
 * @see <a href="https://squawkhq.com/docs/prefer-bigint-over-int">Prefer bigint over int</a>
 * @see <a href="https://squawkhq.com/docs/prefer-bigint-over-smallint">Prefer bigint over smallint</a>
 * @since 0.60.0
 */
public class PrimaryKeysWithIntegerTypeCheckOnHost extends AbstractCheckOnHost<Column> {

    /**
     * Constructs a new instance of {@code PrimaryKeysWithIntegerTypeCheckOnHost}.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     */
    public PrimaryKeysWithIntegerTypeCheckOnHost(final PgConnection pgConnection) {
        super(Column.class, pgConnection, Diagnostic.PRIMARY_KEYS_WITH_INTEGER_TYPE, ColumnExtractor.of());
    }
}
