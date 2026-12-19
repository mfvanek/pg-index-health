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

import org.junit.jupiter.api.Test;

import static io.github.mfvanek.pg.spring.r2dbc.DatabaseStructureHealthR2dbcProperties.STANDARD_CONNECTION_FACTORY_BEAN_NAME;
import static io.github.mfvanek.pg.spring.r2dbc.DatabaseStructureHealthR2dbcProperties.STANDARD_R2DBC_URL_PROPERTY_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseStructureHealthR2dbcPropertiesTest {

    @Test
    void getterShouldWorkWhenEnabled() {
        final DatabaseStructureHealthR2dbcProperties propertiesEnabled =
            new DatabaseStructureHealthR2dbcProperties(true, STANDARD_CONNECTION_FACTORY_BEAN_NAME, STANDARD_R2DBC_URL_PROPERTY_NAME);
        assertThat(propertiesEnabled.isEnabled())
            .isTrue();
        assertThat(propertiesEnabled.getConnectionFactoryBeanName())
            .isEqualTo(STANDARD_CONNECTION_FACTORY_BEAN_NAME);
        assertThat(propertiesEnabled.getR2dbcUrlPropertyName())
            .isEqualTo(STANDARD_R2DBC_URL_PROPERTY_NAME);
        assertThat(propertiesEnabled)
            .hasToString("DatabaseStructureHealthR2dbcProperties{enabled=true, connectionFactoryBeanName='connectionFactory', r2dbcUrlPropertyName='spring.r2dbc.url'}");
    }

    @Test
    void getterShouldWorkWhenDisabled() {
        final DatabaseStructureHealthR2dbcProperties propertiesDisabled =
            new DatabaseStructureHealthR2dbcProperties(false, "customConnectionFactory", "custom.r2dbc.url");
        assertThat(propertiesDisabled.isEnabled())
            .isFalse();
        assertThat(propertiesDisabled.getConnectionFactoryBeanName())
            .isEqualTo("customConnectionFactory");
        assertThat(propertiesDisabled.getR2dbcUrlPropertyName())
            .isEqualTo("custom.r2dbc.url");
        assertThat(propertiesDisabled)
            .hasToString("DatabaseStructureHealthR2dbcProperties{enabled=false, connectionFactoryBeanName='customConnectionFactory', r2dbcUrlPropertyName='custom.r2dbc.url'}");
    }

    @SuppressWarnings("DataFlowIssue")
    @Test
    void shouldThrowExceptionWhenInvalidArgumentsArePassed() {
        assertThatThrownBy(() -> new DatabaseStructureHealthR2dbcProperties(true, null, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("connectionFactoryBeanName cannot be null");

        assertThatThrownBy(() -> new DatabaseStructureHealthR2dbcProperties(true, "   ", null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("connectionFactoryBeanName cannot be blank");

        assertThatThrownBy(() -> new DatabaseStructureHealthR2dbcProperties(true, "beanName", null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("r2dbcUrlPropertyName cannot be null");

        assertThatThrownBy(() -> new DatabaseStructureHealthR2dbcProperties(true, "beanName", "   "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("r2dbcUrlPropertyName cannot be blank");
    }
}
