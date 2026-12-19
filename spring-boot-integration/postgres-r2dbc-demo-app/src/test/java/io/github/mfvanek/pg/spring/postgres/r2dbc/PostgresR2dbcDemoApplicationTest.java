/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.spring.postgres.r2dbc;

import io.github.mfvanek.pg.connection.PgConnection;
import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class PostgresR2dbcDemoApplicationTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private Environment environment;

    @Test
    void contextLoadsAndContainsPgIndexHealthBeans() {
        assertThat(applicationContext.getBean("connectionFactory"))
            .isInstanceOf(ConnectionFactory.class);

        assertThat(applicationContext.getBean("pgConnection", PgConnection.class))
            .satisfies(c -> assertThat(c.getHost().getPgUrl())
                .isEqualTo(environment.getProperty("spring.r2dbc.url")));

        assertThat(environment.getProperty("spring.r2dbc.url"))
            .isNotBlank()
            .startsWith("r2dbc:postgresql://localhost:")
            .endsWith("/demo_for_pg_index_health_starter");
    }

    @Test
    void classpathShouldNotContainJdbc() {
        assertThatThrownBy(() -> Class.forName("org.postgresql.Driver"))
            .isInstanceOf(ClassNotFoundException.class);
        assertThatThrownBy(() -> Class.forName("org.apache.commons.dbcp2.BasicDataSource"))
            .isInstanceOf(ClassNotFoundException.class);
        assertThatThrownBy(() -> Class.forName("io.github.mfvanek.pg.connection.jdbc.JdbcPgConnection"))
            .isInstanceOf(ClassNotFoundException.class);
    }
}
