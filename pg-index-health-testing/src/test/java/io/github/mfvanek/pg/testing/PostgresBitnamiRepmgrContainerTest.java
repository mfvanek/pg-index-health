/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.testing;

import org.junit.jupiter.api.Test;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PostgresBitnamiRepmgrContainerTest {

    @Test
    void shouldUsePostgresDriver() {
        try (PostgresBitnamiRepmgrContainer container = new PostgresBitnamiRepmgrContainer(prepareDockerImageName(), Map.of())) {
            assertThat(container.getTestQueryString())
                .isEqualTo("SELECT 1");
            assertThat(container.getDriverClassName())
                .isEqualTo("org.postgresql.Driver");
        }
    }

    @Test
    void testEqualsAndHashCode() {
        final PostgreSqlClusterWrapper.PostgreSqlClusterBuilder builder = PostgreSqlClusterWrapper.builder();
        final PostgreSqlClusterAliasHolder aliasHolder = new PostgreSqlClusterAliasHolder();
        try (PostgresBitnamiRepmgrContainer first = new PostgresBitnamiRepmgrContainer(prepareDockerImageName(), aliasHolder.createPrimaryEnvVarsMap(builder));
             PostgresBitnamiRepmgrContainer second = new PostgresBitnamiRepmgrContainer(prepareDockerImageName(), aliasHolder.createStandbyEnvVarsMap(builder))) {
            assertThat(first)
                .isNotNull()
                .isNotEqualTo(null)
                .isEqualTo(first)
                .isNotEqualTo(BigDecimal.ONE)
                .doesNotHaveSameHashCodeAs(aliasHolder.createPrimaryEnvVarsMap(builder))
                .isNotEqualTo(second)
                .doesNotHaveSameHashCodeAs(second);
        }
    }

    private DockerImageName prepareDockerImageName() {
        return DockerImageName.parse("docker.io/bitnamilegacy/postgresql-repmgr")
            .withTag("17.6.0");
    }
}
