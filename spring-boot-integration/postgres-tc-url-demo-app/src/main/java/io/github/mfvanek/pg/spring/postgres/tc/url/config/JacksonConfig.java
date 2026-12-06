/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.postgres.tc.url.config;

import io.github.mfvanek.pg.model.jackson2.PgIndexHealthModelModule;
import org.springframework.boot.jackson2.autoconfigure.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers the pg-index-health Jackson module in the application {@code ObjectMapper}.
 */
@Configuration(proxyBeanMethods = false)
public class JacksonConfig {

    /**
     * Constructs a new instance of {@code JacksonConfig}.
     */
    public JacksonConfig() {
        // explicitly declared constructor for javadoc
    }

    /**
     * Creates a customizer that installs {@link PgIndexHealthModelModule}.
     *
     * @return a new {@link Jackson2ObjectMapperBuilderCustomizer} instance
     */
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer customizer() {
        return builder -> builder.modulesToInstall(new PgIndexHealthModelModule());
    }
}
