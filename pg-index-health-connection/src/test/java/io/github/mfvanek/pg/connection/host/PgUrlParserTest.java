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

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("fast")
class PgUrlParserTest {

    @SuppressWarnings("ConstantConditions")
    @Test
    void forUrlShouldChooseParserByPrefix() {
        assertThat(PgUrlParser.forUrl("jdbc:postgresql://host-1:6432/db_name"))
            .isSameAs(JdbcPgUrlParserImpl.INSTANCE);
        assertThat(PgUrlParser.forUrl("r2dbc:postgresql:failover://host-1:6432,host-2:6432/db_name"))
            .isSameAs(R2dbcPgUrlParserImpl.INSTANCE);
        assertThatThrownBy(() -> PgUrlParser.forUrl("r2dbc:mysql://host-1:3306/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
        assertThatThrownBy(() -> PgUrlParser.forUrl(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("pgUrl cannot be null");
        assertThatThrownBy(() -> PgUrlParser.forUrl("   "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot be blank");
    }
}
