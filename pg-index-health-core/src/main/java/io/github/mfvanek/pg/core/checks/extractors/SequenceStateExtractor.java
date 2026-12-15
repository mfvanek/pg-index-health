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

import io.github.mfvanek.pg.connection.query.DbRow;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.model.sequence.SequenceState;

/**
 * A mapper from raw data to {@link SequenceState} model.
 *
 * @author Ivan Vakhrushev
 * @since 0.30.0
 */
public final class SequenceStateExtractor implements DbRowExtractor<SequenceState> {

    private SequenceStateExtractor() {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SequenceState extractData(final DbRow row) {
        final String sequenceName = row.getString("sequence_name");
        final String dataType = row.getString("data_type");
        final double remainingPercentage = row.getDouble("remaining_percentage");
        return SequenceState.of(sequenceName, dataType, remainingPercentage);
    }

    /**
     * Creates {@code SequenceStateExtractor} instance.
     *
     * @return {@code SequenceStateExtractor} instance
     */
    public static DbRowExtractor<SequenceState> of() {
        return new SequenceStateExtractor();
    }
}
