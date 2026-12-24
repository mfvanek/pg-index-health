/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.host;

import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("fast")
class R2dbcPgUrlParserTest {

    private static final R2dbcPgUrlParserImpl PARSER = R2dbcPgUrlParserImpl.INSTANCE;

    @Test
    void privateConstructor() {
        assertThatThrownBy(() -> TestUtils.invokePrivateConstructor(R2dbcPgUrlParser.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "r2dbc:postgresql://host-1:6432/db_name",
        "r2dbc:postgresql:failover://host-1:6432,host-2:6432/db_name",
        "r2dbc:pool:postgresql://host-1:6432/db_name",
        "r2dbc:pool:postgresql:failover://host-1:6432,host-2:6432/db_name",
        "r2dbcs:postgresql://host-1:6432/db_name",
        "r2dbcs:postgresql:failover://host-1:6432,host-2:6432/db_name",
        "r2dbcs:pool:postgresql://host-1:6432/db_name",
        "r2dbcs:pool:postgresql:failover://host-1:6432,host-2:6432/db_name"
    })
    void supportsAllForms(final String pgUrl) {
        assertThat(R2dbcPgUrlParser.supports(pgUrl))
            .isTrue();
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void supports() {
        assertThat(R2dbcPgUrlParser.supports("jdbc:postgresql://host-1:6432/db_name")).isFalse();
        assertThat(R2dbcPgUrlParser.supports(R2dbcPgUrlParser.TESTCONTAINERS_PG_URL_PREFIX + "///db_name?TC_IMAGE_TAG=17")).isFalse();
        assertThat(R2dbcPgUrlParser.supports("r2dbc:mysql://host-1:3306/db_name")).isFalse();
        assertThat(R2dbcPgUrlParser.supports("r2dbc:postgresql:other://host-1:6432/db_name")).isFalse();
        assertThat(R2dbcPgUrlParser.supports("")).isFalse();
        assertThat(R2dbcPgUrlParser.supports("   ")).isFalse();
        assertThat(R2dbcPgUrlParser.supports(null)).isFalse();
    }

    @Test
    void hasMultipleHosts() {
        assertThat(R2dbcPgUrlParser.hasMultipleHosts("r2dbc:postgresql://host-1:6432/db_name")).isFalse();
        assertThat(R2dbcPgUrlParser.hasMultipleHosts("r2dbc:postgresql:failover://host-1:6432/db_name")).isFalse();
        assertThat(R2dbcPgUrlParser.hasMultipleHosts("r2dbc:pool:postgresql:failover://host-1:6432,host-2:6432/db_name")).isTrue();
        assertThatThrownBy(() -> R2dbcPgUrlParser.hasMultipleHosts("jdbc:postgresql://host-1:6432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
    }

    @Test
    void extractHostNames() {
        assertThat(PARSER.extractHostNames("r2dbc:postgresql:failover://host-2:6432,host-1,host-2:6432/db_name?targetServerType=primary"))
            .containsExactly(Map.entry("host-1", 5432), Map.entry("host-2", 6432))
            .isUnmodifiable();
        assertThat(PARSER.extractHostNames("r2dbcs:pool:postgresql://user:p@ss@host-1/db_name"))
            .containsExactly(Map.entry("host-1", 5432));
        assertThat(PARSER.extractHostNames("r2dbc:postgresql://host-1:6432"))
            .containsExactly(Map.entry("host-1", 6432));
    }

    @Test
    void shouldRejectMultipleHostsWithoutFailover() {
        assertThatThrownBy(() -> PARSER.extractHostNames("r2dbc:postgresql://host-1:6432,host-2:6432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl with prefix r2dbc:postgresql:// cannot contain multiple hosts");
        assertThatThrownBy(() -> PARSER.extractNameWithPortAndUrlForEachHost("r2dbc:pool:postgresql://host-1:6432,host-2:6432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl with prefix r2dbc:pool:postgresql:// cannot contain multiple hosts");
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void shouldRejectInvalidUrls() {
        assertThatThrownBy(() -> PARSER.extractHostNames(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("pgUrl cannot be null");
        assertThatThrownBy(() -> PARSER.extractHostNames(""))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot be blank");
        assertThatThrownBy(() -> PARSER.extractHostNames("jdbc:postgresql://host-1:6432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
    }

    @Test
    void extractNamesAndUrlsForEachHost() {
        assertThat(PARSER.extractNameWithPortAndUrlForEachHost(
            "r2dbc:postgresql:failover://user:password@host-2:6432,host-1/db_name?targetServerType=primary&sslMode=require"))
            .containsExactly(
                Map.entry("host-1:5432", "r2dbc:postgresql://user:password@host-1:5432/db_name?targetServerType=any&sslMode=require"),
                Map.entry("host-2:6432", "r2dbc:postgresql://user:password@host-2:6432/db_name?targetServerType=any&sslMode=require"))
            .isUnmodifiable();
        assertThat(PARSER.extractNameWithPortAndUrlForEachHost("r2dbcs:pool:postgresql:failover://host-1:6432,host-2:6432/db_name?targetServerType=secondary"))
            .containsExactly(
                Map.entry("host-1:6432", "r2dbcs:postgresql://host-1:6432/db_name?targetServerType=secondary"),
                Map.entry("host-2:6432", "r2dbcs:postgresql://host-2:6432/db_name?targetServerType=secondary"));
        assertThat(PARSER.extractNameWithPortAndUrlForEachHost("r2dbc:pool:postgresql://host-1/db_name?maxSize=3"))
            .containsExactly(Map.entry("host-1:5432", "r2dbc:postgresql://host-1:5432/db_name?maxSize=3"));
        assertThat(PARSER.extractNameWithPortAndUrlForEachHost("r2dbc:postgresql://host-1/db_name"))
            .containsExactly(Map.entry("host-1:5432", "r2dbc:postgresql://host-1:5432/db_name"));
        assertThat(PARSER.extractNameWithPortAndUrlForEachHost("r2dbc:postgresql://host-1?sslMode=require"))
            .containsExactly(Map.entry("host-1:5432", "r2dbc:postgresql://host-1:5432?sslMode=require"));
    }

    @Test
    void parametersMayContainSlashesAndAtSigns() {
        final String pgUrl = "r2dbc:postgresql://host-1/db_name?sslRootCert=/home/user@corp/root.crt";
        assertThat(PARSER.extractHostNames(pgUrl))
            .containsExactly(Map.entry("host-1", 5432));
        assertThat(PARSER.extractNameWithPortAndUrlForEachHost(pgUrl))
            .containsExactly(Map.entry("host-1:5432", "r2dbc:postgresql://host-1:5432/db_name?sslRootCert=/home/user@corp/root.crt"));
        assertThat(R2dbcPgUrlParser.maskCredentials(pgUrl))
            .isEqualTo(pgUrl);
        assertThat(PARSER.extractHostNames("r2dbc:postgresql://host-1?applicationName=a@b"))
            .containsExactly(Map.entry("host-1", 5432));
    }

    @Test
    void shouldRejectInvalidHosts() {
        assertThatThrownBy(() -> PARSER.extractHostNames("r2dbc:postgresql:///db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl must contain at least one host");
        assertThatThrownBy(() -> PARSER.extractHostNames("r2dbc:postgresql://user:password@/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl must contain at least one host");
        assertThatThrownBy(() -> PARSER.extractHostNames("r2dbc:postgresql:failover://,/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot contain an empty host");
        assertThatThrownBy(() -> PARSER.extractHostNames("r2dbc:postgresql:failover://host-1, /db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot contain an empty host");
        assertThatThrownBy(() -> PARSER.extractHostNames("r2dbc:postgresql://host-1:/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl contains an invalid host: the expected format is host:port");
        assertThatThrownBy(() -> PARSER.extractHostNames("r2dbc:postgresql://[::1]/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl contains an invalid host: the expected format is host:port");
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void maskCredentials() {
        assertThat(R2dbcPgUrlParser.maskCredentials("r2dbc:postgresql://user:p@ss@host-1:5432/db_name?email=a@b"))
            .isEqualTo("r2dbc:postgresql://*****@host-1:5432/db_name?email=a@b");
        assertThat(R2dbcPgUrlParser.maskCredentials("r2dbcs:pool:postgresql:failover://user@host-1,host-2"))
            .isEqualTo("r2dbcs:pool:postgresql:failover://*****@host-1,host-2");
        assertThat(R2dbcPgUrlParser.maskCredentials("r2dbc:postgresql://@host-1:5432"))
            .isEqualTo("r2dbc:postgresql://*****@host-1:5432");
        assertThat(R2dbcPgUrlParser.maskCredentials("r2dbc:postgresql://host-1:5432/@db_name"))
            .isEqualTo("r2dbc:postgresql://host-1:5432/@db_name");
        assertThat(R2dbcPgUrlParser.maskCredentials("r2dbc:postgresql://host-1?user=a@b"))
            .isEqualTo("r2dbc:postgresql://host-1?user=a@b");
        assertThat(R2dbcPgUrlParser.maskCredentials("r2dbc:postgresql://user:secret@host-1/db_name?sslPassword=secret&sslMode=require"))
            .isEqualTo("r2dbc:postgresql://*****@host-1/db_name?sslPassword=*****&sslMode=require");
        assertThatThrownBy(() -> R2dbcPgUrlParser.maskCredentials(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("pgUrl cannot be null");
        assertThatThrownBy(() -> R2dbcPgUrlParser.maskCredentials("jdbc:postgresql://host-1:5432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void withoutConnectionPool() {
        assertThat(R2dbcPgUrlParser.withoutConnectionPool("r2dbc:pool:postgresql://host-1/db_name?maxSize=3"))
            .isEqualTo("r2dbc:postgresql://host-1/db_name?maxSize=3");
        assertThat(R2dbcPgUrlParser.withoutConnectionPool("r2dbcs:pool:postgresql:failover://user@host-1,host-2/db_name"))
            .isEqualTo("r2dbcs:postgresql:failover://user@host-1,host-2/db_name");
        assertThat(R2dbcPgUrlParser.withoutConnectionPool("r2dbc:postgresql://host-1/db_name?options=pool:x"))
            .isEqualTo("r2dbc:postgresql://host-1/db_name?options=pool:x");
        assertThatThrownBy(() -> R2dbcPgUrlParser.withoutConnectionPool(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("pgUrl cannot be null");
        assertThatThrownBy(() -> R2dbcPgUrlParser.withoutConnectionPool(" "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot be blank");
        assertThatThrownBy(() -> R2dbcPgUrlParser.withoutConnectionPool("jdbc:postgresql://host-1:5432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
    }

    @Test
    void isReplicaUrl() {
        assertThat(PARSER.isReplicaUrl("r2dbc:postgresql://host-1:6432/db_name?targetServerType=primary")).isFalse();
        assertThat(PARSER.isReplicaUrl("r2dbc:postgresql://host-1:6432/db_name?targetServerType=any")).isFalse();
        assertThat(PARSER.isReplicaUrl("r2dbc:postgresql://host-1:6432/db_name?targetServerType=preferSecondary")).isFalse();
        assertThat(PARSER.isReplicaUrl("r2dbc:postgresql://host-1:6432/db_name?targetServerType=slave")).isFalse();
        assertThat(PARSER.isReplicaUrl("r2dbc:postgresql://host-1:6432/db_name?targetServerType=secondary")).isTrue();
    }

    @Test
    void withPrimaryTargetServerType() {
        assertThat(PARSER.withPrimaryTargetServerType("r2dbc:postgresql://user:password@host-1:6432/db_name?targetServerType=any&sslMode=require#fragment"))
            .isEqualTo("r2dbc:postgresql://user:password@host-1:6432/db_name?sslMode=require&targetServerType=primary#fragment");
        assertThat(PARSER.withPrimaryTargetServerType("r2dbc:pool:postgresql://host-1/db_name#a?b"))
            .isEqualTo("r2dbc:pool:postgresql://host-1/db_name?targetServerType=primary#a?b");
        assertThat(PARSER.withPrimaryTargetServerType("r2dbc:postgresql://host-1:6432"))
            .isEqualTo("r2dbc:postgresql://host-1:6432?targetServerType=primary");
        assertThatThrownBy(() -> PARSER.withPrimaryTargetServerType("jdbc:postgresql://host-1:6432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
    }

    @Test
    void constructUrlParametersShouldAddDefaultValues() {
        assertThat(PARSER.constructUrlParameters(Map.of()))
            .isEqualTo("?connectTimeout=1s&hostRecheckTime=2s&targetServerType=primary");
        assertThat(PARSER.constructUrlParameters(Map.of("targetServerType", "any", "sslMode", "require")))
            .isEqualTo("?connectTimeout=1s&hostRecheckTime=2s&sslMode=require&targetServerType=any");
    }

    @Test
    void buildCommonUrlToPrimary() {
        assertThat(R2dbcPgUrlParser.buildCommonUrlToPrimary("r2dbc:postgresql://user:password@host:6432/db1", "r2dbc:postgresql://host/db1"))
            .isEqualTo("r2dbc:postgresql:failover://host:5432,host:6432/db1?connectTimeout=1s&hostRecheckTime=2s&targetServerType=primary");
        assertThat(R2dbcPgUrlParser.buildCommonUrlToPrimary(Set.of("r2dbc:postgresql://host2:5432/db1", "r2dbc:postgresql:failover://host:5432,host:6432/db1"),
            Map.of("hostRecheckTime", "PT10S")))
            .isEqualTo("r2dbc:postgresql:failover://host2:5432,host:5432,host:6432/db1?connectTimeout=1s&hostRecheckTime=PT10S&targetServerType=primary");
        assertThat(R2dbcPgUrlParser.buildCommonUrlToPrimary("r2dbc:pool:postgresql://host:6432/db1", "r2dbc:postgresql://host/db1"))
            .isEqualTo("r2dbc:postgresql:failover://host:5432,host:6432/db1?connectTimeout=1s&hostRecheckTime=2s&targetServerType=primary");
        assertThat(R2dbcPgUrlParser.buildCommonUrlToPrimary(Set.of("r2dbc:postgresql://host:6432/db1", "r2dbc:postgresql://host/db1"), Map.of("connectTimeout", "5s")))
            .isEqualTo("r2dbc:postgresql:failover://host:5432,host:6432/db1?connectTimeout=5s&hostRecheckTime=2s&targetServerType=primary");
        assertThat(R2dbcPgUrlParser.buildCommonUrlToPrimary(Set.of("r2dbc:postgresql://host:6432/db1")))
            .isEqualTo("r2dbc:postgresql:failover://host:6432/db1?connectTimeout=1s&hostRecheckTime=2s&targetServerType=primary");
    }

    @Test
    void buildCommonUrlToPrimaryShouldKeepSsl() {
        assertThat(R2dbcPgUrlParser.buildCommonUrlToPrimary("r2dbcs:postgresql://host:6432/db1", "r2dbcs:pool:postgresql://host/db1"))
            .isEqualTo("r2dbcs:postgresql:failover://host:5432,host:6432/db1?connectTimeout=1s&hostRecheckTime=2s&targetServerType=primary");
        assertThatThrownBy(() -> R2dbcPgUrlParser.buildCommonUrlToPrimary("r2dbcs:postgresql://host:6432/db1", "r2dbc:postgresql://host/db1"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrls cannot mix URLs with different schemes: [r2dbc:postgresql:failover://, r2dbcs:postgresql:failover://]");
    }

    @Test
    void buildCommonUrlToPrimaryShouldMaskCredentialsInErrors() {
        final Set<String> pgUrls = Set.of("r2dbc:postgresql://user:secret@host:5432/?sslMode=require");
        assertThatThrownBy(() -> R2dbcPgUrlParser.buildCommonUrlToPrimary(pgUrls))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrls contains a connection string without a database name: r2dbc:postgresql://*****@host:5432/?sslMode=require");
    }

    @Test
    void shouldNotPrintUnencodedCredentialsInErrors() {
        assertThatThrownBy(() -> PARSER.extractHostNames("r2dbc:postgresql://user:pa/ss@host:5432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl contains an invalid host: the expected format is host:port");
        assertThatThrownBy(() -> PARSER.extractHostNames("r2dbc:postgresql://user:pa?ss@host:5432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl contains an invalid host: the expected format is host:port");
    }

    @Test
    void fragmentShouldNotHideParameters() {
        assertThat(PARSER.extractHostNames("r2dbc:postgresql://host-1:6432#fragment"))
            .containsExactly(Map.entry("host-1", 6432));
        assertThat(PARSER.extractDatabaseName("r2dbc:postgresql://host-1/db_name#fragment"))
            .isEqualTo("/db_name");
        assertThat(PARSER.extractDatabaseName("r2dbc:postgresql://host-1/db_name?sslMode=require#fragment"))
            .isEqualTo("/db_name");
        assertThat(R2dbcPgUrlParser.buildCommonUrlToPrimary("r2dbc:postgresql://host-1/db_name#fragment", "r2dbc:postgresql://host-2/db_name#fragment"))
            .isEqualTo("r2dbc:postgresql:failover://host-1:5432,host-2:5432/db_name?connectTimeout=1s&hostRecheckTime=2s&targetServerType=primary");
    }
}
