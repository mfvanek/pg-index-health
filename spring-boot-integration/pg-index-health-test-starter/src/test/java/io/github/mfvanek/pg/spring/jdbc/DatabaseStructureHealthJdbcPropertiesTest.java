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

import org.junit.jupiter.api.Test;

import static io.github.mfvanek.pg.spring.jdbc.DatabaseStructureHealthJdbcProperties.STANDARD_DATASOURCE_BEAN_NAME;
import static io.github.mfvanek.pg.spring.jdbc.DatabaseStructureHealthJdbcProperties.STANDARD_DATASOURCE_PASSWORD_PROPERTY_NAME;
import static io.github.mfvanek.pg.spring.jdbc.DatabaseStructureHealthJdbcProperties.STANDARD_DATASOURCE_URL_PROPERTY_NAME;
import static io.github.mfvanek.pg.spring.jdbc.DatabaseStructureHealthJdbcProperties.STANDARD_DATASOURCE_USERNAME_PROPERTY_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseStructureHealthJdbcPropertiesTest {

    @Test
    void getterShouldWorkWhenEnabled() {
        final DatabaseStructureHealthJdbcProperties propertiesEnabled =
            new DatabaseStructureHealthJdbcProperties(true, STANDARD_DATASOURCE_BEAN_NAME, STANDARD_DATASOURCE_URL_PROPERTY_NAME,
                STANDARD_DATASOURCE_USERNAME_PROPERTY_NAME, STANDARD_DATASOURCE_PASSWORD_PROPERTY_NAME);
        assertThat(propertiesEnabled.isEnabled())
            .isTrue();
        assertThat(propertiesEnabled.getDatasourceBeanName())
            .isEqualTo(STANDARD_DATASOURCE_BEAN_NAME);
        assertThat(propertiesEnabled.getDatasourceUrlPropertyName())
            .isEqualTo(STANDARD_DATASOURCE_URL_PROPERTY_NAME);
        assertThat(propertiesEnabled.getDatasourceUsernamePropertyName())
            .isEqualTo("spring.datasource.username");
        assertThat(propertiesEnabled.getDatasourcePasswordPropertyName())
            .isEqualTo("spring.datasource.password");
        assertThat(propertiesEnabled)
            .hasToString("DatabaseStructureHealthJdbcProperties{enabled=true, datasourceBeanName='dataSource', datasourceUrlPropertyName='spring.datasource.url', " +
                "datasourceUsernamePropertyName='spring.datasource.username', datasourcePasswordPropertyName='spring.datasource.password'}");
    }

    @Test
    void getterShouldWorkWhenDisabled() {
        final DatabaseStructureHealthJdbcProperties propertiesDisabled =
            new DatabaseStructureHealthJdbcProperties(false, "customDataSource", "custom.datasource.url", "custom.datasource.username", "custom.datasource.password");
        assertThat(propertiesDisabled.isEnabled())
            .isFalse();
        assertThat(propertiesDisabled.getDatasourceBeanName())
            .isEqualTo("customDataSource");
        assertThat(propertiesDisabled.getDatasourceUrlPropertyName())
            .isEqualTo("custom.datasource.url");
        assertThat(propertiesDisabled.getDatasourceUsernamePropertyName())
            .isEqualTo("custom.datasource.username");
        assertThat(propertiesDisabled.getDatasourcePasswordPropertyName())
            .isEqualTo("custom.datasource.password");
        assertThat(propertiesDisabled)
            .hasToString("DatabaseStructureHealthJdbcProperties{enabled=false, datasourceBeanName='customDataSource', datasourceUrlPropertyName='custom.datasource.url', " +
                "datasourceUsernamePropertyName='custom.datasource.username', datasourcePasswordPropertyName='custom.datasource.password'}");
    }

    @SuppressWarnings("DataFlowIssue")
    @Test
    void shouldThrowExceptionWhenInvalidArgumentsArePassed() {
        assertThatThrownBy(() -> new DatabaseStructureHealthJdbcProperties(true, null, null, "username", "password"))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("datasourceBeanName cannot be null");

        assertThatThrownBy(() -> new DatabaseStructureHealthJdbcProperties(true, "", null, "username", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("datasourceBeanName cannot be blank");

        assertThatThrownBy(() -> new DatabaseStructureHealthJdbcProperties(true, "   ", null, "username", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("datasourceBeanName cannot be blank");

        assertThatThrownBy(() -> new DatabaseStructureHealthJdbcProperties(true, "beanName", null, "username", "password"))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("datasourceUrlPropertyName cannot be null");

        assertThatThrownBy(() -> new DatabaseStructureHealthJdbcProperties(true, "beanName", "", "username", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("datasourceUrlPropertyName cannot be blank");

        assertThatThrownBy(() -> new DatabaseStructureHealthJdbcProperties(true, "beanName", "   ", "username", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("datasourceUrlPropertyName cannot be blank");

        assertThatThrownBy(() -> new DatabaseStructureHealthJdbcProperties(true, "beanName", "url", null, "password"))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("datasourceUsernamePropertyName cannot be null");

        assertThatThrownBy(() -> new DatabaseStructureHealthJdbcProperties(true, "beanName", "url", "   ", "password"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("datasourceUsernamePropertyName cannot be blank");

        assertThatThrownBy(() -> new DatabaseStructureHealthJdbcProperties(true, "beanName", "url", "username", null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("datasourcePasswordPropertyName cannot be null");

        assertThatThrownBy(() -> new DatabaseStructureHealthJdbcProperties(true, "beanName", "url", "username", "   "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("datasourcePasswordPropertyName cannot be blank");
    }
}
