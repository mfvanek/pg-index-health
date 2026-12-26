/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.jdbc;

import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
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
    void shouldReturnNullWithoutConnectionDetails() {
        // Spring Boot does not create them for an embedded database
        assertThat(ConnectionDetailsUrlResolver.resolve(new DefaultListableBeanFactory(), AutoConfigurationTestBase.DATA_SOURCE_MOCK))
            .isNull();
    }

    @Test
    void shouldIgnoreConnectionDetailsCreatedFromPropertiesWithoutUrl() {
        // E.g. for an XA data source: such connection details throw an exception instead of returning a URL. Their class is not public
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(DataSourceProperties.class);
            context.registerBeanDefinition("jdbcConnectionDetails", BeanDefinitionBuilder
                .genericBeanDefinition("org.springframework.boot.jdbc.autoconfigure.PropertiesJdbcConnectionDetails")
                .getBeanDefinition());
            context.refresh();

            assertThat(ConnectionDetailsUrlResolver.resolve(context, AutoConfigurationTestBase.DATA_SOURCE_MOCK))
                .isNull();
        }
    }
}
