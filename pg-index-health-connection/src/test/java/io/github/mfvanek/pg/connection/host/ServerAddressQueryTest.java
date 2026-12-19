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

import io.github.mfvanek.pg.connection.query.DbRow;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;
import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ServerAddressQueryTest {

    @Test
    void privateConstructor() {
        assertThatThrownBy(() -> TestUtils.invokePrivateConstructor(ServerAddressQuery.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void urlExtractorShouldBuildUrl() {
        assertThatThrownBy(() -> ServerAddressQuery.urlExtractor(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("urlHeader cannot be null");

        final DbRow row = mock(DbRow.class);
        when(row.getObject("host_name", String.class)).thenReturn("db-container");
        when(row.getLong("port")).thenReturn(5432L);
        when(row.getString("database_name")).thenReturn("demo");
        assertThat(ServerAddressQuery.urlExtractor(JdbcPgUrlParser.URL_HEADER).extractData(row))
            .isEqualTo("jdbc:postgresql://db-container:5432/demo");
        assertThat(ServerAddressQuery.urlExtractor(R2dbcPgUrlParser.URL_HEADER).extractData(row))
            .isEqualTo("r2dbc:postgresql://db-container:5432/demo");
    }

    @SuppressWarnings("PMD.AvoidUsingHardCodedIP")
    @Test
    void urlExtractorShouldFailWhenServerAddressIsIpv6() {
        final DbRow row = mock(DbRow.class);
        when(row.getObject("host_name", String.class)).thenReturn(null);
        when(row.getString("server_address")).thenReturn("2001:db8::1");
        final DbRowExtractor<String> extractor = ServerAddressQuery.urlExtractor(JdbcPgUrlParser.URL_HEADER);
        assertThatThrownBy(() -> extractor.extractData(row))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Server address 2001:db8::1 is not supported: pass a connection string with the host name");
    }
}
