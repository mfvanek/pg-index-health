/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.model.index;

import io.github.mfvanek.pg.model.column.Column;
import io.github.mfvanek.pg.model.dbobject.PgObjectType;
import nl.jqno.equalsverifier.EqualsVerifier;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DuplicatedIndexesTest {

    @Test
    void withTheSameTable() {
        final DuplicatedIndexes index = DuplicatedIndexes.of(List.of(
            indexOf("t", "i1", 101L),
            indexOf("t", "i2", 202L)));
        assertThat(index).isNotNull();
        assertThat(index.getTableName()).isEqualTo("t");
        assertThat(index.getTotalSize()).isEqualTo(303L);
        assertThat(index.getName())
            .isEqualTo("i1,i2");
        assertThat(index.getObjectType())
            .isEqualTo(PgObjectType.INDEX);
    }

    @Test
    void shouldKeepGivenOrder() {
        final DuplicatedIndexes indexes = DuplicatedIndexes.of(List.of(
            indexOf("t1", "i3", 303L),
            indexOf("t1", "i1", 101L),
            indexOf("t1", "i2", 202L)));
        assertThat(indexes).isNotNull();
        assertThat(indexes.getTotalSize()).isEqualTo(606L);

        assertThat(indexes.getIndexes())
            .hasSize(3)
            .usingRecursiveFieldByFieldElementComparator()
            .containsExactly(
                indexOf("t1", "i3", 303L),
                indexOf("t1", "i1", 101L),
                indexOf("t1", "i2", 202L))
            .isUnmodifiable();
        assertThat(indexes.getName())
            .isEqualTo("i3,i1,i2");
    }

    @Test
    void shouldCreateDefensiveCopyOfIndexesList() {
        final List<IndexWithColumns> sourceIndexes = new ArrayList<>(List.of(
            indexOf("t1", "i3", 303L),
            indexOf("t1", "i1", 101L),
            indexOf("t1", "i2", 202L)));
        final DuplicatedIndexes indexes = DuplicatedIndexes.of(sourceIndexes);

        final IndexWithColumns fourth = indexOf("t1", "i4", 404L);
        sourceIndexes.add(fourth);

        assertThat(indexes.getIndexes())
            .hasSize(3)
            .doesNotContain(fourth)
            .isUnmodifiable();
        assertThat(indexes.getName())
            .isEqualTo("i3,i1,i2");
    }

    @Test
    void testToString() {
        final DuplicatedIndexes indexes = DuplicatedIndexes.of(List.of(
            indexOf("t", "i3", 303L),
            indexOf("t", "i1", 101L)));
        assertThat(indexes)
            .hasToString("""
                DuplicatedIndexes{tableName='t', totalSize=404, indexes=[\
                IndexWithColumns{tableName='t', indexName='i3', indexSizeInBytes=303, \
                columns=[Column{tableName='t', columnName='c', notNull=false, columnType='integer'}]}, \
                IndexWithColumns{tableName='t', indexName='i1', indexSizeInBytes=101, \
                columns=[Column{tableName='t', columnName='c', notNull=false, columnType='integer'}]}]}""");
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void withoutIndexes() {
        assertThatThrownBy(() -> DuplicatedIndexes.of(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("indexes cannot be null");

        final List<IndexWithColumns> firstIndexes = List.of();
        assertThatThrownBy(() -> DuplicatedIndexes.of(firstIndexes))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("rows cannot be empty");

        final List<IndexWithColumns> secondIndexes = List.of(indexOf("t", "i", 1L));
        assertThatThrownBy(() -> DuplicatedIndexes.of(secondIndexes))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("rows should contains at least two items");
    }

    @Test
    void withDifferentTables() {
        final List<IndexWithColumns> indexes = List.of(
            indexOf("t1", "i1", 1L),
            indexOf("t2", "i2", 2L));
        assertThatThrownBy(() -> DuplicatedIndexes.of(indexes))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Table name is not the same within given rows");
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void testEqualsAndHashCode() {
        final DuplicatedIndexes first = DuplicatedIndexes.of(List.of(
            indexOf("t1", "i1", 101L),
            indexOf("t1", "i2", 202L)));
        final DuplicatedIndexes second = DuplicatedIndexes.of(List.of(
            indexOf("t1", "i3", 301L),
            indexOf("t1", "i4", 402L)));
        final DuplicatedIndexes third = DuplicatedIndexes.of(List.of(
            indexOf("t2", "i5", 101L),
            indexOf("t2", "i6", 202L)));

        assertThat(first.equals(null)).isFalse();
        //noinspection EqualsBetweenInconvertibleTypes
        assertThat(first.equals(Integer.MAX_VALUE)).isFalse();

        // self
        assertThat(first)
            .isEqualTo(first)
            .hasSameHashCodeAs(first);

        // the same
        final DuplicatedIndexes theSame = DuplicatedIndexes.of(
            indexOf("t1", "i1", 505L), // different size
            IndexWithColumns.of(Index.of("t1", "i2", 606L), Column.of("t1", "x", true, "text")) // different size and columns
        );
        assertThat(theSame)
            .isEqualTo(first)
            .hasSameHashCodeAs(first);

        // different order: the first index is the one that can be dropped
        final DuplicatedIndexes reversed = DuplicatedIndexes.of(
            indexOf("t1", "i2", 202L),
            indexOf("t1", "i1", 101L));
        assertThat(reversed)
            .isNotEqualTo(first)
            .doesNotHaveSameHashCodeAs(first);

        // others
        assertThat(second)
            .isNotEqualTo(first)
            .doesNotHaveSameHashCodeAs(first);

        assertThat(third)
            .isNotEqualTo(first)
            .doesNotHaveSameHashCodeAs(first)
            .isNotEqualTo(second)
            .doesNotHaveSameHashCodeAs(second);
    }

    @Test
    void equalsHashCodeShouldAdhereContracts() {
        EqualsVerifier.forClass(DuplicatedIndexes.class)
            .withIgnoredFields("totalSize", "name")
            .verify();
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void compareToTest() {
        final DuplicatedIndexes first = DuplicatedIndexes.of(indexOf("t1", "i1", 1L), indexOf("t1", "i2", 1L));
        final DuplicatedIndexes theSame = DuplicatedIndexes.of(indexOf("t1", "i1", 2L), indexOf("t1", "i2", 2L));
        final DuplicatedIndexes reversed = DuplicatedIndexes.of(indexOf("t1", "i2", 1L), indexOf("t1", "i1", 1L));
        final DuplicatedIndexes secondName = DuplicatedIndexes.of(indexOf("t1", "i3", 1L), indexOf("t1", "i4", 1L));
        final DuplicatedIndexes secondTable = DuplicatedIndexes.of(indexOf("t2", "i1", 1L), indexOf("t2", "i2", 1L));

        assertThatThrownBy(() -> first.compareTo(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("other cannot be null");

        assertThat(first)
            .isEqualByComparingTo(first)
            .isEqualByComparingTo(theSame)
            .isLessThan(reversed)
            .isLessThan(secondName)
            .isLessThan(secondTable);

        assertThat(secondName)
            .isGreaterThan(first)
            .isGreaterThan(reversed)
            .isLessThan(secondTable);

        assertThat(secondTable)
            .isGreaterThan(first)
            .isGreaterThan(secondName);
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void newFactoryConstructor() {
        assertThatThrownBy(() -> DuplicatedIndexes.of(null, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("firstObject cannot be null");

        final IndexWithColumns firstIndex = indexOf("t", "i1", 1L);
        assertThatThrownBy(() -> DuplicatedIndexes.of(firstIndex, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("secondObject cannot be null");

        final IndexWithColumns secondIndex = indexOf("t", "i2", 2L);
        final IndexWithColumns fourthIndex = indexOf("t", "i4", 4L);
        assertThatThrownBy(() -> DuplicatedIndexes.of(firstIndex, secondIndex, null, fourthIndex))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("otherObjects cannot contain nulls");

        final DuplicatedIndexes indexes = DuplicatedIndexes.of(
            indexOf("t", "i3", 3L),
            indexOf("t", "i1", 1L),
            indexOf("t", "i2", 2L),
            indexOf("t", "i4", 4L));
        assertThat(indexes.getName())
            .isEqualTo("i3,i1,i2,i4");
        assertThat(indexes.getTotalSize())
            .isEqualTo(10L);
    }

    private static IndexWithColumns indexOf(final String tableName, final String indexName, final long indexSize) {
        return IndexWithColumns.of(Index.of(tableName, indexName, indexSize), Column.of(tableName, "c", false, "integer"));
    }
}
