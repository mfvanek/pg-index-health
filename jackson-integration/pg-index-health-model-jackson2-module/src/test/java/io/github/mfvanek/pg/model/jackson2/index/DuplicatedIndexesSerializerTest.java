/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.model.jackson2.index;

import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import io.github.mfvanek.pg.model.column.Column;
import io.github.mfvanek.pg.model.context.PgContext;
import io.github.mfvanek.pg.model.index.DuplicatedIndexes;
import io.github.mfvanek.pg.model.index.Index;
import io.github.mfvanek.pg.model.index.IndexWithColumns;
import io.github.mfvanek.pg.model.jackson2.support.ObjectMapperTestBase;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DuplicatedIndexesSerializerTest extends ObjectMapperTestBase {

    @Test
    void serializationShouldWork() throws IOException {
        final PgContext ctx = PgContext.ofDefault();
        final DuplicatedIndexes original = DuplicatedIndexes.of(List.of(
            IndexWithColumns.of(Index.of(ctx, "t", "i2", 202L), Column.ofBigint(ctx, "t", "c1"), Column.ofNullableText(ctx, "t", "c2")),
            IndexWithColumns.of(Index.of(ctx, "t", "i1", 101L), Column.ofBigint(ctx, "t", "c1"))));
        assertThat(objectMapper.writeValueAsString(original))
            .isEqualTo("""
                {"tableName":"t","totalSize":303,"indexes":[\
                {"index":{"tableName":"t","indexName":"i2","indexSizeInBytes":202},"columns":[\
                {"tableName":"t","columnName":"c1","notNull":true,"columnType":"bigint"},\
                {"tableName":"t","columnName":"c2","notNull":false,"columnType":"text"}]},\
                {"index":{"tableName":"t","indexName":"i1","indexSizeInBytes":101},"columns":[\
                {"tableName":"t","columnName":"c1","notNull":true,"columnType":"bigint"}]}]}""");
        final DuplicatedIndexes restored = objectMapper.readValue(objectMapper.writeValueAsBytes(original), DuplicatedIndexes.class);
        assertThat(restored)
            .usingRecursiveComparison()
            .isEqualTo(original);
    }

    @Test
    void deserializationShouldThrowExceptionOnMissingFields() {
        assertThatThrownBy(() -> objectMapper.readValue("{}", DuplicatedIndexes.class))
            .isInstanceOf(MismatchedInputException.class)
            .hasMessageStartingWith("Missing required field: indexes");
    }
}
