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

    @Test
    void contextLoadsAndContainsPgIndexHealthBeans() {
        assertThat(applicationContext.getBean("dataSource"))
            .isInstanceOf(HikariDataSource.class);

        assertThat(applicationContext.getBean("pgConnection", PgConnection.class).getHost().getPgUrl())
            .as("the address of the primary container inside the Docker network")
            .matches("jdbc:postgresql://\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}:5432/customdatabase");

        assertThat(environment.getProperty(DATASOURCE_URL_PROP_NAME))
            .as("multi-host URL to the primary node of the cluster")
            .startsWith("jdbc:postgresql://localhost:")
            .contains(",localhost:")
            .contains("targetServerType=primary");
    }
}
