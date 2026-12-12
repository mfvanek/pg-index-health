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

import io.github.mfvanek.pg.core.checks.common.ResultSetExtractor;
import io.github.mfvanek.pg.core.utils.ColumnsDataParser;
import io.github.mfvanek.pg.model.column.Column;
import io.github.mfvanek.pg.model.column.ColumnsAware;
import io.github.mfvanek.pg.model.index.IndexWithColumns;
import io.github.mfvanek.pg.model.validation.Validators;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * A mapper from raw data with multiple columns to {@link IndexWithColumns} model.
 *
 * @author Ivan Vakhrushev
 * @since 0.14.6
 */
public final class IndexWithColumnsExtractor implements ResultSetExtractor<IndexWithColumns> {

    private final String indexNameField;
    private final String indexSizeField;
    private final String columnsField;

    private IndexWithColumnsExtractor(final String indexNameField,
                                      final String indexSizeField,
                                      final String columnsField) {
        this.indexNameField = indexNameField;
        this.indexSizeField = indexSizeField;
        this.columnsField = columnsField;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IndexWithColumns extractData(final ResultSet resultSet) throws SQLException {
        final String tableName = resultSet.getString(TableExtractor.TABLE_NAME);
        final String indexName = resultSet.getString(indexNameField);
        final long indexSize = resultSet.getLong(indexSizeField);
        final Array columnsArray = resultSet.getArray(columnsField);
        final String[] rawColumns = (String[]) columnsArray.getArray();
        final List<Column> columns = ColumnsDataParser.parseRawColumnsInForeignKeyOrIndex(tableName, rawColumns);
        return IndexWithColumns.of(tableName, indexName, indexSize, columns);
    }

    /**
     * Creates {@code IndexWithColumnsExtractor} instance.
     * It reads the {@code index_name}, {@code index_size} and {@code columns} fields.
     *
     * @return {@code IndexWithColumnsExtractor} instance
     */
    public static ResultSetExtractor<IndexWithColumns> of() {
        return new IndexWithColumnsExtractor(IndexExtractor.INDEX_NAME, IndexExtractor.INDEX_SIZE, ColumnsAware.COLUMNS_FIELD);
    }

    /**
     * Creates {@code IndexWithColumnsExtractor} instance for the second index of a pair (duplicated/intersected index) with given prefix.
     * It reads the {@code <prefix>_index_name}, {@code <prefix>_index_size} and {@code <prefix>_index_columns} fields.
     *
     * @param prefix given prefix; must not be blank
     * @return {@code IndexWithColumnsExtractor} instance
     * @since 0.60.0
     */
    public static ResultSetExtractor<IndexWithColumns> withPrefix(final String prefix) {
        Validators.notBlank(prefix, "prefix");
        return new IndexWithColumnsExtractor(prefix + "_" + IndexExtractor.INDEX_NAME, prefix + "_" + IndexExtractor.INDEX_SIZE, prefix + "_index_columns");
    }
}
