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
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.r2dbc.autoconfigure.R2dbcConnectionDetails;
import org.springframework.boot.r2dbc.autoconfigure.R2dbcProperties;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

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
        "r2dbc:postgresql:failover://host-1,host-2/demo",
        "r2dbc:tc:postgresql:///demo?TC_IMAGE_TAG=17"
    })
    void shouldReturnNullWhenHostCannotBeUsedInUrl(final String r2dbcUrl) {
        assertThat(ConnectionDetailsUrlResolver.resolve(beanFactoryWith(ConnectionFactoryOptions.parse(r2dbcUrl))))
            .isNull();
    }

    @Test
    void shouldReturnNullWithoutConnectionDetails() {
        // Spring Boot does not create them for an embedded database
        assertThat(ConnectionDetailsUrlResolver.resolve(new DefaultListableBeanFactory()))
            .isNull();
    }

    @Test
    void shouldIgnoreConnectionDetailsCreatedFromProperties() {
        // Spring Boot cannot parse every URL supported by the library: such connection details throw an exception. Their class is not public
        final R2dbcProperties properties = new R2dbcProperties();
        properties.setUrl("r2dbc:postgresql://localhost:5432/demo?user=app");
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(R2dbcProperties.class, () -> properties);
            context.registerBeanDefinition("r2dbcConnectionDetails", BeanDefinitionBuilder
                .genericBeanDefinition("org.springframework.boot.r2dbc.autoconfigure.R2dbcAutoConfiguration$PropertiesR2dbcConnectionDetails")
                .getBeanDefinition());
            context.refresh();

            assertThat(ConnectionDetailsUrlResolver.resolve(context))
                .isNull();
        }
    }

    private static BeanFactory beanFactoryWith(final ConnectionFactoryOptions options) {
        final DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        beanFactory.registerSingleton("r2dbcConnectionDetails", (R2dbcConnectionDetails) () -> options);
        return beanFactory;
    }
}
