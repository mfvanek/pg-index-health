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

import nl.jqno.equalsverifier.EqualsVerifier;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Tag("fast")
class PgHostImplTest {

    @Test
    void ofUrl() {
        assertThatThrownBy(() -> PgHostImpl.ofUrl("jdbc:postgresql://host-4:6432,host-2:6432,host-3:6432,host-1:6432/db_name?ssl=true&sslmode=require"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl couldn't contain multiple hosts");
    }

    @Test
    void ofUrlWithMultipleHosts() {
        assertThatThrownBy(() -> PgHostImpl.ofUrl("jdbc:postgresql://host-4:6432,host-2:6432,host-3:6432,host-1:6432/db_name?ssl=true&sslmode=require"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl couldn't contain multiple hosts");
    }

    @Test
    void ofSecondaryUrl() {
        final PgHost host = PgHostImpl.ofUrl("jdbc:postgresql://host-3:6432/db_name?ssl=true&sslmode=require&targetServerType=secondary");
        assertThat(host).isNotNull();
        assertThat(host.getName()).isEqualTo("host-3");
        assertThat(host.getPort()).isEqualTo(6432);
        assertThat(host.getPgUrl()).isEqualTo("jdbc:postgresql://host-3:6432/db_name?ssl=true&sslmode=require&targetServerType=secondary");
        assertThat(host.canBePrimary()).isFalse();
        assertThat(host.cannotBePrimary()).isTrue();
    }

    @Test
    void ofR2dbcUrl() {
        final PgHost host = PgHostImpl.ofUrl("r2dbc:pool:postgresql://user:password@host-1/db_name?targetServerType=secondary");
        assertThat(host.getName()).isEqualTo("host-1");
        assertThat(host.getPort()).isEqualTo(5432);
        assertThat(host.getPgUrl()).isEqualTo("r2dbc:pool:postgresql://user:password@host-1/db_name?targetServerType=secondary");
        assertThat(host.canBePrimary()).isFalse();
        assertThat(host)
            .hasToString("PgHostImpl{pgUrl='r2dbc:pool:postgresql://*****@host-1/db_name?targetServerType=secondary', hostName=host-1, port=5432, maybePrimary=false}");
        assertThatThrownBy(() -> PgHostImpl.ofUrl("r2dbc:postgresql:failover://host-1,host-2/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl couldn't contain multiple hosts");
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void withInvalidValues() {
        assertThatThrownBy(() -> PgHostImpl.ofUrl(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("pgUrl cannot be null");
        assertThatThrownBy(() -> PgHostImpl.ofUrl(""))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot be blank");
        assertThatThrownBy(() -> PgHostImpl.ofUrl("host"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
        assertThatThrownBy(() -> PgHostImpl.ofUrl("jdbc:postgresql://:6432"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl contains an invalid host: the expected format is host:port");
        assertThatThrownBy(() -> PgHostImpl.ofUrl("jdbc:postgresql://localhost:1023"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("the port number must be in the range from 1024 to 65535");
        assertThatThrownBy(() -> PgHostImpl.ofUrl("jdbc:postgresql://localhost:65536"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("the port number must be in the range from 1024 to 65535");
    }

    @Test
    void ofUncompletedUrl() {
        final PgHost host = PgHostImpl.ofUrl("jdbc:postgresql://host-1:6432");
        assertThat(host).isNotNull();
        assertThat(host.getName()).isEqualTo("host-1");
        assertThat(host.getPort()).isEqualTo(6432);
        assertThat(host.getPgUrl()).isEqualTo("jdbc:postgresql://host-1:6432");
    }

    @Test
    void toStringTest() {
        assertThat(PgHostImpl.ofUrl("jdbc:postgresql://primary:5432"))
            .hasToString("PgHostImpl{pgUrl='jdbc:postgresql://primary:5432', hostName=primary, port=5432, maybePrimary=true}");
        final PgHost hostWithPassword = PgHostImpl.ofUrl("jdbc:postgresql://primary:5432/db_name?user=x&password=secret");
        assertThat(hostWithPassword)
            .hasToString("PgHostImpl{pgUrl='jdbc:postgresql://primary:5432/db_name?user=x&password=*****', hostName=primary, port=5432, maybePrimary=true}");
        assertThat(hostWithPassword.getPgUrl())
            .isEqualTo("jdbc:postgresql://primary:5432/db_name?user=x&password=secret");
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void equalsAndHashCode() {
        final PgHost first = PgHostImpl.ofUrl("jdbc:postgresql://host-1:6432/db_name?ssl=true&sslmode=require");
        final PgHost theSame = PgHostImpl.ofUrl("jdbc:postgresql://host-1:6432/db_name?ssl=true&sslmode=require");
        final PgHost second = PgHostImpl.ofUrl("jdbc:postgresql://primary:5432");

        assertThat(first.equals(null)).isFalse();
        //noinspection EqualsBetweenInconvertibleTypes
        assertThat(first.equals(Integer.MAX_VALUE)).isFalse();

        // self
        assertThat(first)
            .isEqualTo(first)
            .hasSameHashCodeAs(first);

        // the same
        assertThat(theSame)
            .isEqualTo(first)
            .hasSameHashCodeAs(first);

        // others
        assertThat(second)
            .isNotEqualTo(first)
            .doesNotHaveSameHashCodeAs(first);

        // another implementation of PgHost
        final PgHost pgHostMock = mock(PgHost.class);
        when(pgHostMock.canBePrimary()).thenReturn(Boolean.TRUE);
        when(pgHostMock.getName()).thenReturn("primary");
        when(pgHostMock.getPgUrl()).thenReturn("jdbc:postgresql://primary:5432");
        assertThat(pgHostMock)
            .isNotEqualTo(second)
            .satisfies(h -> {
                assertThat(h.canBePrimary()).isEqualTo(second.canBePrimary());
                assertThat(h.getName()).isEqualTo(second.getName());
                assertThat(h.getPgUrl()).isEqualTo(second.getPgUrl());
            });
    }

    @Test
    void equalsHashCodeShouldAdhereContracts() {
        EqualsVerifier.forClass(PgHostImpl.class)
            .withIgnoredFields("pgUrl", "maybePrimary", "pgUrlMasked")
            .verify();
    }
}
