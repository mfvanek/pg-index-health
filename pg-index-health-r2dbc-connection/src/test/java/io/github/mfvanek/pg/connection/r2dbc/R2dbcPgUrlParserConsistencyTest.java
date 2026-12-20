/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.r2dbc;

import io.github.mfvanek.pg.connection.host.PgUrlParser;
import io.github.mfvanek.pg.connection.host.R2dbcPgUrlParser;
import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that {@link R2dbcPgUrlParser} understands URLs the same way as r2dbc-spi, r2dbc-pool and r2dbc-postgresql do.
 */
@Tag("fast")
class R2dbcPgUrlParserConsistencyTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "r2dbc:postgresql://host-1:6432/db_name",
        "r2dbc:postgresql://user:password@host-1/db_name?sslMode=disable",
        "r2dbc:postgresql:failover://host-2:6432,host-1/db_name?targetServerType=primary",
        "r2dbc:postgresql:failover://user:password@host-1:6432,host-2:6433/db_name?targetServerType=secondary&hostRecheckTime=2s",
        "r2dbc:pool:postgresql://host-1:6432/db_name?maxSize=3",
        "r2dbc:pool:postgresql:failover://host-1:6432,host-2:6432/db_name?targetServerType=primary",
        "r2dbcs:postgresql://host-1:6432/db_name",
        "r2dbcs:postgresql:failover://host-1:6432,host-2:6432/db_name",
        "r2dbcs:pool:postgresql://host-1/db_name",
        "r2dbcs:pool:postgresql:failover://host-1:6432,host-2:6432/db_name",
        "r2dbc:postgresql://host-1/db_name?applicationName=/home/user@corp/app",
        "r2dbc:pool:postgresql:failover://user:password@host-1,host-2:6432?applicationName=a@b/c"
    })
    void parserShouldAgreeWithDriver(final String pgUrl) {
        final ConnectionFactoryOptions options = ConnectionFactoryOptions.parse(pgUrl);
        final PgUrlParser parser = PgUrlParser.forUrl(pgUrl);
        assertThat(parser.extractHostNames(pgUrl))
            .isEqualTo(hostsOf(options));
        final ConnectionFactoryOptions optionsWithoutPool = ConnectionFactoryOptions.parse(R2dbcPgUrlParser.withoutConnectionPool(pgUrl));
        assertThat(optionsWithoutPool.getValue(ConnectionFactoryOptions.DRIVER))
            .isEqualTo("postgresql");
        assertThat(hostsOf(optionsWithoutPool))
            .isEqualTo(hostsOf(options));
        assertThat(optionsWithoutPool.getValue(ConnectionFactoryOptions.SSL))
            .isEqualTo(options.getValue(ConnectionFactoryOptions.SSL));
        assertThat(ConnectionFactories.supports(options))
            .isTrue();
        assertThat(ConnectionFactories.get(options.mutate()
            .option(ConnectionFactoryOptions.USER, "user")
            .option(ConnectionFactoryOptions.PASSWORD, "password")
            .build()))
            .isNotNull();

        assertThat(parser.extractNameWithPortAndUrlForEachHost(pgUrl))
            .allSatisfy(e -> {
                final ConnectionFactoryOptions singleHostOptions = ConnectionFactoryOptions.parse(e.getValue());
                assertThat(singleHostOptions.getValue(ConnectionFactoryOptions.HOST) + ":" + singleHostOptions.getValue(ConnectionFactoryOptions.PORT))
                    .isEqualTo(e.getKey());
                assertThat(singleHostOptions.getValue(ConnectionFactoryOptions.DATABASE))
                    .isEqualTo(options.getValue(ConnectionFactoryOptions.DATABASE));
                assertThat(singleHostOptions.getValue(ConnectionFactoryOptions.DRIVER))
                    .isEqualTo("postgresql");
                assertThat(singleHostOptions.getValue(ConnectionFactoryOptions.PROTOCOL))
                    .isNull();
                assertThat(singleHostOptions.getValue(ConnectionFactoryOptions.SSL))
                    .isEqualTo(options.getValue(ConnectionFactoryOptions.SSL));
                assertThat(singleHostOptions.getValue(ConnectionFactoryOptions.USER))
                    .isEqualTo(options.getValue(ConnectionFactoryOptions.USER));
                assertThat(singleHostOptions.getValue(ConnectionFactoryOptions.PASSWORD))
                    .isEqualTo(options.getValue(ConnectionFactoryOptions.PASSWORD));
            });
    }

    /**
     * Mirrors how r2dbc-postgresql reads hosts: several hosts are a comma-separated value of the HOST option,
     * a single host has a separate PORT option.
     */
    private static List<Map.Entry<String, Integer>> hostsOf(final ConnectionFactoryOptions options) {
        final String hosts = String.valueOf(options.getRequiredValue(ConnectionFactoryOptions.HOST));
        final Integer port = (Integer) options.getValue(ConnectionFactoryOptions.PORT);
        return Arrays.stream(hosts.split(","))
            .map(h -> {
                final String[] hostParts = h.split(":");
                if (hostParts.length == 2) {
                    return Map.entry(hostParts[0], Integer.valueOf(hostParts[1]));
                }
                return Map.entry(h, Objects.requireNonNullElse(port, 5432));
            })
            .distinct()
            .sorted(Map.Entry.comparingByKey())
            .toList();
    }
}
