/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.postgres.r2dbc.config;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.NonNull;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Environment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Map;

@UtilityClass
class ConfigurableEnvironmentMutator {

    static final String R2DBC_URL_PROP_NAME = "spring.r2dbc.url";

    static String getR2dbcUrl(@NonNull final PostgreSQLContainer postgreSQLContainer) {
        return "r2dbc:postgresql://" + postgreSQLContainer.getHost() + ':' + postgreSQLContainer.getFirstMappedPort() + '/' +
            postgreSQLContainer.getDatabaseName();
    }

    static boolean addR2dbcUrlIfNeed(@NonNull final PostgreSQLContainer postgreSQLContainer,
                                     @NonNull final Environment environment) {
        if (environment.getProperty(R2DBC_URL_PROP_NAME) == null &&
            environment instanceof final ConfigurableEnvironment configurableEnvironment) {
            final MutablePropertySources mps = configurableEnvironment.getPropertySources();
            mps.addFirst(new MapPropertySource("connectionString",
                Map.ofEntries(Map.entry(R2DBC_URL_PROP_NAME, getR2dbcUrl(postgreSQLContainer)))));
            return true;
        }
        return false;
    }
}
