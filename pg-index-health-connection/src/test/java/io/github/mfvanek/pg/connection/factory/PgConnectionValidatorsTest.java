/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.factory;

import io.github.mfvanek.pg.connection.host.PgUrlParser;
import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("fast")
class PgConnectionValidatorsTest {

    @Test
    void privateConstructor() {
        assertThatThrownBy(() -> TestUtils.invokePrivateConstructor(PgConnectionValidators.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void connectionUrlsNotEmptyAndValid() {
        assertThat(PgConnectionValidators.connectionUrlsNotEmptyAndValid(List.of("r2dbc:postgresql://host-1:5432/db", "r2dbc:pool:postgresql://host-2:5432/db")))
            .isSameAs(PgUrlParser.forUrl("r2dbc:postgresql://host-1:5432/db"));

        final List<String> invalidUrls = List.of("jdbc:postgresql:/", "jdb:postgresl://");
        assertThatThrownBy(() -> PgConnectionValidators.connectionUrlsNotEmptyAndValid(invalidUrls))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");

        final List<String> mixedUrls = List.of("jdbc:postgresql://host-1:5432/db", "r2dbc:postgresql://host-2:5432/db");
        assertThatThrownBy(() -> PgConnectionValidators.connectionUrlsNotEmptyAndValid(mixedUrls))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("connectionUrl has invalid format");
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void timeoutIsPositive() {
        final Duration timeout = Duration.ofNanos(1L);
        assertThat(PgConnectionValidators.timeoutIsPositive(timeout))
            .isSameAs(timeout);
        assertThatThrownBy(() -> PgConnectionValidators.timeoutIsPositive(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("timeout cannot be null");
        assertThatThrownBy(() -> PgConnectionValidators.timeoutIsPositive(Duration.ZERO))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("timeout must be positive");
        final Duration negative = Duration.ofMillis(-1L);
        assertThatThrownBy(() -> PgConnectionValidators.timeoutIsPositive(negative))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("timeout must be positive");
    }
}
