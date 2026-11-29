/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.fixtures.support.statements;

import java.util.List;

/**
 * Represents a database statement that creates partitioned tables (including multi-level ones) with and without data,
 * and partitioned tables (at any level of the hierarchy) without partitions.
 */
public class CreatePartitionedTableWithNoDataStatement extends AbstractDbStatement {

    /**
     * Constructs a new instance of {@code CreatePartitionedTableWithNoDataStatement}.
     */
    public CreatePartitionedTableWithNoDataStatement() {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected List<String> getSqlToExecute() {
        return List.of(
            """
                create table if not exists {schemaName}.partitioned_table_with_no_data(
                    id  bigint,
                    val text
                ) partition by range (id);""",
            """
                create table if not exists {schemaName}.partitioned_table_with_no_data_p1
                    partition of {schemaName}.partitioned_table_with_no_data for values from (1) to (100);""",
            """
                create table if not exists {schemaName}.partitioned_table_with_no_data_p2
                    partition of {schemaName}.partitioned_table_with_no_data for values from (100) to (200);""",
            // Two-level empty partitioned table: all leaf partitions have no data — should be detected
            """
                create table if not exists {schemaName}.two_level_partitioned_empty(
                    id     bigint,
                    region text,
                    val    text
                ) partition by range (id);""",
            """
                create table if not exists {schemaName}.two_level_partitioned_empty_p1
                    partition of {schemaName}.two_level_partitioned_empty
                    for values from (1) to (1000) partition by list (region);""",
            """
                create table if not exists {schemaName}.two_level_partitioned_empty_p1_us
                    partition of {schemaName}.two_level_partitioned_empty_p1 for values in ('us');""",
            """
                create table if not exists {schemaName}.two_level_partitioned_empty_p1_eu
                    partition of {schemaName}.two_level_partitioned_empty_p1 for values in ('eu');""",
            // Two-level partitioned table with data in a leaf partition — should NOT be detected
            """
                create table if not exists {schemaName}.two_level_partitioned_with_data(
                    id     bigint,
                    region text,
                    val    text
                ) partition by range (id);""",
            """
                create table if not exists {schemaName}.two_level_partitioned_with_data_p1
                    partition of {schemaName}.two_level_partitioned_with_data
                    for values from (1) to (1000) partition by list (region);""",
            """
                create table if not exists {schemaName}.two_level_partitioned_with_data_p1_us
                    partition of {schemaName}.two_level_partitioned_with_data_p1 for values in ('us');""",
            """
                create table if not exists {schemaName}.two_level_partitioned_with_data_p1_eu
                    partition of {schemaName}.two_level_partitioned_with_data_p1 for values in ('eu');""",
            "insert into {schemaName}.two_level_partitioned_with_data (id, region, val) values (50, 'us', 'hello');",
            // Multi-level partitioned table where some levels have no partitions:
            // orders (p) -> orders_2026 (p) -> orders_2026_q1 (p) -> orders_2026_01 (r)
            //                               -> orders_2026_q2 (p) - has no partitions
            //            -> orders_2027 (p) - has no partitions
            """
                create table if not exists {schemaName}.orders(
                    id         bigint,
                    created_at timestamptz not null
                ) partition by range (created_at);""",
            """
                create table if not exists {schemaName}.orders_2026
                    partition of {schemaName}.orders
                    for values from ('2026-01-01') to ('2027-01-01') partition by range (created_at);""",
            """
                create table if not exists {schemaName}.orders_2026_q1
                    partition of {schemaName}.orders_2026
                    for values from ('2026-01-01') to ('2026-04-01') partition by range (created_at);""",
            """
                create table if not exists {schemaName}.orders_2026_01
                    partition of {schemaName}.orders_2026_q1 for values from ('2026-01-01') to ('2026-02-01');""",
            """
                create table if not exists {schemaName}.orders_2026_q2
                    partition of {schemaName}.orders_2026
                    for values from ('2026-04-01') to ('2026-07-01') partition by range (created_at);""",
            """
                create table if not exists {schemaName}.orders_2027
                    partition of {schemaName}.orders
                    for values from ('2027-01-01') to ('2028-01-01') partition by range (created_at);""",
            "insert into {schemaName}.orders (id, created_at) values (1, '2026-01-15');",
            // Chain of partitioned tables without any leaf partition: chain_a (p) -> chain_b (p) -> chain_c (p)
            """
                create table if not exists {schemaName}.chain_a(
                    id  bigint,
                    val text
                ) partition by range (id);""",
            """
                create table if not exists {schemaName}.chain_b
                    partition of {schemaName}.chain_a for values from (1) to (1000) partition by range (id);""",
            """
                create table if not exists {schemaName}.chain_c
                    partition of {schemaName}.chain_b for values from (1) to (100) partition by range (id);""",
            // Partitioned table with a quoted name and without partitions
            """
                create table if not exists {schemaName}."EmptyPartitioned"(
                    id  bigint,
                    val text
                ) partition by range (id);"""
        );
    }
}
