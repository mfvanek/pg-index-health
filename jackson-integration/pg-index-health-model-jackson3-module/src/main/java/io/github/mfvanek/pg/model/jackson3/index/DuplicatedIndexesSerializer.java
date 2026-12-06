/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.model.jackson3.index;

import io.github.mfvanek.pg.model.index.DuplicatedIndexes;
import io.github.mfvanek.pg.model.table.TableNameAware;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * A custom JSON serializer for the {@link DuplicatedIndexes} class.
 *
 * @author Ivan Vakhrushev
 * @since 0.41.0
 */
public class DuplicatedIndexesSerializer extends ValueSerializer<DuplicatedIndexes> {

    /**
     * Constructs a new instance of {@code DuplicatedIndexesSerializer}.
     */
    public DuplicatedIndexesSerializer() {
        // explicitly declared constructor for javadoc
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void serialize(final DuplicatedIndexes value, final JsonGenerator gen, final SerializationContext ctxt) {
        gen.writeStartObject();
        gen.writeStringProperty(TableNameAware.TABLE_NAME_FIELD, value.getTableName());
        gen.writeNumberProperty(DuplicatedIndexes.TOTAL_SIZE_FIELD, value.getTotalSize());
        ctxt.defaultSerializeProperty(DuplicatedIndexes.INDEXES_FIELD, value.getIndexes(), gen);
        gen.writeEndObject();
    }
}
