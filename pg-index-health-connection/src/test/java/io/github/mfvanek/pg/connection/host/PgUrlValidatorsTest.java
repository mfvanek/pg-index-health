/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.host;

import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("fast")
class PgUrlValidatorsTest {

    @Test
    void privateConstructor() {
        assertThatThrownBy(() -> TestUtils.invokePrivateConstructor(PgUrlValidators.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @SuppressWarnings("DataFlowIssue")
    @Test
    void jdbcUrlNotBlankAndValidShouldAcceptOnlyJdbcUrls() {
        assertThat(PgUrlValidators.jdbcUrlNotBlankAndValid("jdbc:postgresql://host-1:6432/db_name"))
            .isEqualTo("jdbc:postgresql://host-1:6432/db_name");
        assertThatThrownBy(() -> PgUrlValidators.jdbcUrlNotBlankAndValid("r2dbc:postgresql://host-1:6432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
        assertThatThrownBy(() -> PgUrlValidators.jdbcUrlNotBlankAndValid("  "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot be blank");
        assertThatThrownBy(() -> PgUrlValidators.jdbcUrlNotBlankAndValid(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("pgUrl cannot be null");
    }

    @SuppressWarnings("DataFlowIssue")
    @Test
    void r2dbcUrlNotBlankAndValidShouldAcceptOnlyR2dbcUrls() {
        assertThat(PgUrlValidators.r2dbcUrlNotBlankAndValid("r2dbc:pool:postgresql://host-1:6432/db_name"))
            .isEqualTo("r2dbc:pool:postgresql://host-1:6432/db_name");
        assertThatThrownBy(() -> PgUrlValidators.r2dbcUrlNotBlankAndValid("jdbc:postgresql://host-1:6432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
        assertThatThrownBy(() -> PgUrlValidators.r2dbcUrlNotBlankAndValid("  "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot be blank");
        assertThatThrownBy(() -> PgUrlValidators.r2dbcUrlNotBlankAndValid(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("pgUrl cannot be null");
    }

    @Test
    void portInAcceptableRange() {
        assertThatThrownBy(() -> PgUrlValidators.portInAcceptableRange(1023))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("the port number must be in the range from 1024 to 65535");
        assertThatThrownBy(() -> PgUrlValidators.portInAcceptableRange(65_536))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("the port number must be in the range from 1024 to 65535");
        assertThat(PgUrlValidators.portInAcceptableRange(1024))
            .isEqualTo(1024);
        assertThat(PgUrlValidators.portInAcceptableRange(65_535))
            .isEqualTo(65_535);
    }
}
