/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.r2dbc;

import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.r2dbc.autoconfigure.R2dbcConnectionDetails;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConnectionDetailsUrlResolverTest {

    @Test
    void privateConstructor() {
        assertThatThrownBy(() -> TestUtils.invokePrivateConstructor(ConnectionDetailsUrlResolver.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldBuildUrlForConnectionPool() {
        assertThat(ConnectionDetailsUrlResolver.resolve(beanFactoryWith(ConnectionFactoryOptions.parse("r2dbc:pool:postgresql://remote-host:6432/demo"))))
            .isEqualTo("r2dbc:postgresql://remote-host:6432/demo");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "r2dbc:mysql://remote-host:3306/demo",
        "r2dbc:pool:mysql://remote-host:3306/demo",
        "r2dbc:postgresql://[::1]:5432/demo",
        "r2dbc:postgresql://remote-host:80/demo",
        "r2dbc:postgresql:failover://host-1,host-2/demo"
    })
    void shouldReturnNullWhenHostCannotBeUsedInUrl(final String r2dbcUrl) {
        assertThat(ConnectionDetailsUrlResolver.resolve(beanFactoryWith(ConnectionFactoryOptions.parse(r2dbcUrl))))
            .isNull();
    }

    private static BeanFactory beanFactoryWith(final ConnectionFactoryOptions options) {
        final DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        beanFactory.registerSingleton("r2dbcConnectionDetails", (R2dbcConnectionDetails) () -> options);
        return beanFactory;
    }
}
