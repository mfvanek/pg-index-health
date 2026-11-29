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
import io.github.mfvanek.pg.core.checks.extractors.TableExtractor;
import io.github.mfvanek.pg.model.table.Table;

/**
 * Check for partitioned tables that have no partitions on a specific host.
 * <p>
 * A partitioned table does not store data itself, so any insert into a partitioned table without partitions fails
 * with the error "no partition of relation ... found for row".
 * Intermediate levels of a multi-level partition hierarchy are checked as well:
 * only the deepest partitioned table without partitions is reported.
 *
 * @author Ivan Vakhrushev
 * @see <a href="https://www.postgresql.org/docs/current/ddl-partitioning.html">Table Partitioning</a>
 * @since 0.60.0
 */
public class PartitionedTablesWithoutPartitionsCheckOnHost extends AbstractCheckOnHost<Table> {

    /**
     * Constructs a new instance of {@code PartitionedTablesWithoutPartitionsCheckOnHost}.
     *
     * @param pgConnection the connection to the PostgreSQL database; must not be null
     */
    public PartitionedTablesWithoutPartitionsCheckOnHost(final PgConnection pgConnection) {
        super(Table.class, pgConnection, Diagnostic.PARTITIONED_TABLES_WITHOUT_PARTITIONS, TableExtractor.of());
    }
}
