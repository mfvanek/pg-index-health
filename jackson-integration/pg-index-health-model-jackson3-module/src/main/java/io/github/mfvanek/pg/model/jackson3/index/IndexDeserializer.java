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

import io.github.mfvanek.pg.model.index.Index;
import io.github.mfvanek.pg.model.index.IndexNameAware;
import io.github.mfvanek.pg.model.index.IndexSizeAware;
import io.github.mfvanek.pg.model.jackson3.common.ModelDeserializer;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;

/**
 * A deserializer for {@link Index} objects, enabling JSON deserialization into immutable {@code Index} instances.
 *
 * @author Ivan Vakhrushev
 * @since 0.41.0
 */
public class IndexDeserializer extends ModelDeserializer<Index> {

    /**
     * Constructs a new instance of {@code IndexDeserializer}.
     */
    public IndexDeserializer() {
        // explicitly declared constructor for javadoc
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Index deserialize(final JsonParser p, final DeserializationContext ctxt) {
        final JsonNode rootNode = ctxt.readTree(p);
        final String tableName = getTableName(ctxt, rootNode);
        final String indexName = getStringField(ctxt, rootNode, IndexNameAware.INDEX_NAME_FIELD);
        final long indexSizeInBytes = getLongField(ctxt, rootNode, IndexSizeAware.INDEX_SIZE_IN_BYTES_FIELD);
        return Index.of(tableName, indexName, indexSizeInBytes);
    }
}
