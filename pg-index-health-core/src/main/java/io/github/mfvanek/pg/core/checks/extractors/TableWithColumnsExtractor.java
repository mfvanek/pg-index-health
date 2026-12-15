/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.checks.extractors;

import io.github.mfvanek.pg.connection.query.DbRow;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.core.utils.ColumnsDataParser;
import io.github.mfvanek.pg.model.column.Column;
import io.github.mfvanek.pg.model.column.ColumnsAware;
import io.github.mfvanek.pg.model.table.Table;
import io.github.mfvanek.pg.model.table.TableWithColumns;

import java.util.List;

/**
 * A mapper from raw data to {@link TableWithColumns} model.
 *
 * @author Ivan Vakhrushev
 * @since 0.14.6
 */
public final class TableWithColumnsExtractor implements DbRowExtractor<TableWithColumns> {

    private TableWithColumnsExtractor() {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TableWithColumns extractData(final DbRow row) {
        final String tableName = row.getString(TableExtractor.TABLE_NAME);
        final long tableSize = row.getLong(TableExtractor.TABLE_SIZE);
        final String[] rawColumns = row.getStringArray(ColumnsAware.COLUMNS_FIELD);
        final List<Column> columns = ColumnsDataParser.parseRawColumnsInTable(tableName, rawColumns);
        return TableWithColumns.of(Table.of(tableName, tableSize), columns);
    }

    /**
     * Creates {@code TableWithColumnsExtractor} instance.
     *
     * @return {@code TableWithColumnsExtractor} instance
     */
    public static DbRowExtractor<TableWithColumns> of() {
        return new TableWithColumnsExtractor();
    }
}
