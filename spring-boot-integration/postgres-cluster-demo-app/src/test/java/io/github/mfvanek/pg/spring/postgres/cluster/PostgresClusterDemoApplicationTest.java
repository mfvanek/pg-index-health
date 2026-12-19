/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.postgres.cluster;

import com.zaxxer.hikari.HikariDataSource;
import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.testing.PostgreSqlClusterWrapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;

import static io.github.mfvanek.pg.spring.postgres.cluster.config.DatabaseConfig.DATASOURCE_URL_PROP_NAME;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class PostgresClusterDemoApplicationTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private Environment environment;

    @Autowired
    private PostgreSqlClusterWrapper cluster;

    @Test
    void contextLoadsAndContainsPgIndexHealthBeans() {
        assertThat(applicationContext.getBean("dataSource"))
            .isInstanceOf(HikariDataSource.class);

        assertThat(applicationContext.getBean("pgConnection", PgConnection.class).getHost())
            .as("the primary host among the hosts of the multi-host URL")
            .isEqualTo(PgHostImpl.ofUrl(cluster.getFirstContainerJdbcUrl()));

        assertThat(environment.getProperty(DATASOURCE_URL_PROP_NAME))
            .as("multi-host URL to the primary node of the cluster")
            .startsWith("jdbc:postgresql://localhost:")
            .contains(",localhost:")
            .contains("targetServerType=primary");
    }
}
