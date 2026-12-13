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

import java.util.List;

/**
 * Represents an entity that is aware of and can provide a list of indexes with their columns.
 *
 * @author Ivan Vakhrushev
 * @see IndexWithColumns
 * @since 0.13.3
 */
public interface IndexesAware {

    /**
     * Retrieves a list of indexes associated with this entity.
     *
     * @return a non-null list of indexes with their columns. The list may be empty if no indexes are available.
     */
    List<IndexWithColumns> getIndexes();
}
