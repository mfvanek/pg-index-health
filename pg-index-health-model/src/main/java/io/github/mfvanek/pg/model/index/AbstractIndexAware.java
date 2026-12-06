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

import io.github.mfvanek.pg.model.dbobject.DbObject;
import io.github.mfvanek.pg.model.dbobject.PgObjectType;
import io.github.mfvanek.pg.model.table.TableNameAware;

import java.util.Objects;

/**
 * Abstract base class for database objects that are associated with a specific index.
 *
 * @author Ivan Vakhrushev
 * @since 0.15.0
 */
public abstract class AbstractIndexAware implements DbObject, TableNameAware, IndexSizeAware {

    /**
     * The {@link Index} instance associated with this object.
     */
    protected final Index index;

    AbstractIndexAware(final Index index) {
        this.index = Objects.requireNonNull(index, INDEX_FIELD + " cannot be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final String getTableName() {
        return index.getTableName();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final String getName() {
        return index.getName();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final PgObjectType getObjectType() {
        return index.getObjectType();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final long getIndexSizeInBytes() {
        return index.getIndexSizeInBytes();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final String getIndexName() {
        return index.getIndexName();
    }

    /**
     * Retrieves the {@link Index} instance associated with this object.
     *
     * @return the associated {@code Index} instance
     * @author Ivan Vakhrushev
     * @since 0.20.3
     */
    public final Index toIndex() {
        return index;
    }
}
