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

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.ObjectCodec;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import io.github.mfvanek.pg.model.index.DuplicatedIndexes;
import io.github.mfvanek.pg.model.index.IndexWithColumns;
import io.github.mfvanek.pg.model.jackson2.common.ModelDeserializer;

import java.io.IOException;
import java.util.List;

/**
 * A deserializer for {@link DuplicatedIndexes} objects, enabling JSON deserialization into immutable {@code DuplicatedIndexes} instances.
 *
 * @author Ivan Vakhrushev
 * @since 0.20.3
 */
public class DuplicatedIndexesDeserializer extends ModelDeserializer<DuplicatedIndexes> {

    /**
     * Constructs a new instance of {@code DuplicatedIndexesDeserializer}.
     */
    public DuplicatedIndexesDeserializer() {
        // explicitly declared constructor for javadoc
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DuplicatedIndexes deserialize(final JsonParser p, final DeserializationContext ctxt) throws IOException {
        final ObjectCodec codec = p.getCodec();
        final JsonNode rootNode = codec.readTree(p);
        final JavaType listType = ctxt.getTypeFactory().constructCollectionType(List.class, IndexWithColumns.class);
        final JsonNode indexesNode = getNotNullNode(ctxt, rootNode, DuplicatedIndexes.INDEXES_FIELD);
        try (JsonParser duplicatedIndexesParser = indexesNode.traverse(codec)) {
            final List<IndexWithColumns> duplicatedIndexes = codec.readValue(duplicatedIndexesParser, listType);
            return DuplicatedIndexes.of(duplicatedIndexes);
        }
    }
}
