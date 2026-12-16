/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.autoconfigure;

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.core.checks.common.DatabaseCheckOnHost;
import io.github.mfvanek.pg.core.checks.common.Diagnostic;
import io.github.mfvanek.pg.core.checks.host.StandardChecksOnHost;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class DatabaseStructureChecksAutoConfigurationTest {

    private static final PgConnection PG_CONNECTION_MOCK = mock(PgConnection.class);
    private static final List<Class<?>> CHECK_TYPES = new StandardChecksOnHost().apply(PG_CONNECTION_MOCK).stream()
        .<Class<?>>map(Object::getClass)
        .toList();
    private static final List<String> EXPECTED_BEANS = CHECK_TYPES.stream()
        .map(DatabaseStructureChecksAutoConfigurationTest::beanName)
        .toList();

    @Test
    void beansCompleteness() {
        assertThat(EXPECTED_BEANS)
            .as("All checks should be registered by the autoconfiguration")
            .hasSize(Diagnostic.values().length)
            .doesNotHaveDuplicates();
    }

    @Test
    void withoutPgConnection() {
        assertWithTestConfig().run(DatabaseStructureChecksAutoConfigurationTest::assertThatChecksAbsent);
    }

    @Test
    void withPgConnection() {
        assertWithTestConfig()
            .withBean(PgConnection.class, () -> PG_CONNECTION_MOCK)
            .run(DatabaseStructureChecksAutoConfigurationTest::assertThatChecksPresent);
    }

    @Test
    void shouldNotCreateChecksWithDisabledProperty() {
        assertWithTestConfig()
            .withPropertyValues("pg.index.health.test.enabled=false")
            .withBean(PgConnection.class, () -> PG_CONNECTION_MOCK)
            .run(DatabaseStructureChecksAutoConfigurationTest::assertThatChecksAbsent);
    }

    @Test
    void shouldCreateChecksWhenPropertyExplicitlySet() {
        assertWithTestConfig()
            .withPropertyValues("pg.index.health.test.enabled=true")
            .withBean(PgConnection.class, () -> PG_CONNECTION_MOCK)
            .run(DatabaseStructureChecksAutoConfigurationTest::assertThatChecksPresent);
    }

    private static ApplicationContextRunner assertWithTestConfig() {
        return new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(DatabaseStructureChecksAutoConfiguration.class));
    }

    private static void assertThatChecksAbsent(final AssertableApplicationContext context) {
        assertThat(context)
            .hasNotFailed()
            .doesNotHaveBean(DatabaseStructureChecksAutoConfiguration.class);
        assertThat(context.getBeanNamesForType(DatabaseCheckOnHost.class))
            .isEmpty();
    }

    private static void assertThatChecksPresent(final AssertableApplicationContext context) {
        assertThat(context)
            .hasNotFailed()
            .hasSingleBean(DatabaseStructureChecksAutoConfiguration.class);
        assertThat(context.getBeanNamesForType(DatabaseCheckOnHost.class))
            .as("Check beans should be registered in the same order as in StandardChecksOnHost")
            .containsExactlyElementsOf(EXPECTED_BEANS);
        assertThat(CHECK_TYPES)
            .allSatisfy(type -> assertThat(context.getBean(beanName(type)))
                .isExactlyInstanceOf(type)
                .extracting("pgConnection")
                .isSameAs(PG_CONNECTION_MOCK));
    }

    private static String beanName(final Class<?> type) {
        final String simpleName = type.getSimpleName();
        return simpleName.substring(0, 1).toLowerCase(Locale.ROOT) + simpleName.substring(1);
    }
}
