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

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("fast")
class JdbcPgUrlParserTest {

    private static final JdbcPgUrlParserImpl PARSER = JdbcPgUrlParserImpl.INSTANCE;

    @Test
    void privateConstructor() {
        assertThatThrownBy(() -> TestUtils.invokePrivateConstructor(JdbcPgUrlParser.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void supports() {
        assertThat(JdbcPgUrlParser.supports("jdbc:postgresql://host-1:6432/db_name")).isTrue();
        assertThat(JdbcPgUrlParser.supports("jdbc:postgresql://")).isTrue();
        assertThat(JdbcPgUrlParser.supports("jdbc:tc:postgresql:17:///db_name")).isFalse();
        assertThat(JdbcPgUrlParser.supports("r2dbc:postgresql://host-1:6432/db_name")).isFalse();
        assertThat(JdbcPgUrlParser.supports("")).isFalse();
        assertThat(JdbcPgUrlParser.supports("   ")).isFalse();
        assertThat(JdbcPgUrlParser.supports(null)).isFalse();
    }

    @Test
    void hasMultipleHosts() {
        assertThat(JdbcPgUrlParser.hasMultipleHosts("jdbc:postgresql://host-1:6432/db_name")).isFalse();
        assertThat(JdbcPgUrlParser.hasMultipleHosts("jdbc:postgresql://host-1:6432,host-2:6432/db_name?targetServerType=primary")).isTrue();
        assertThatThrownBy(() -> JdbcPgUrlParser.hasMultipleHosts("r2dbc:postgresql://host-1:6432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
    }

    @Test
    void shouldRejectR2dbcUrls() {
        assertThatThrownBy(() -> PARSER.extractHostNames("r2dbc:postgresql://host-1:6432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
        assertThatThrownBy(() -> PARSER.extractNameWithPortAndUrlForEachHost("r2dbc:postgresql://host-1:6432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
        assertThatThrownBy(() -> PARSER.isReplicaUrl("r2dbc:postgresql://host-1:6432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
        final Set<String> pgUrls = Set.of("jdbc:postgresql://host:5432/db1", "r2dbc:postgresql://host:6432/db1");
        assertThatThrownBy(() -> JdbcPgUrlParser.buildCommonUrlToPrimary(pgUrls))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
    }

    @Test
    void extractNamesAndUrlsForEachHostWithoutDatabase() {
        assertThat(PARSER.extractNameWithPortAndUrlForEachHost("jdbc:postgresql://host-2:6432,host-1:6432"))
            .containsExactly(
                Map.entry("host-1:6432", "jdbc:postgresql://host-1:6432"),
                Map.entry("host-2:6432", "jdbc:postgresql://host-2:6432"));
    }

    @Test
    void extractNamesAndUrlsForEachHost() {
        assertThat(PARSER.extractNameWithPortAndUrlForEachHost(
            "jdbc:postgresql://host-1:6432,host-2:6432,host-3:6432,host-4:6432/db_name?ssl=true&sslmode=require"))
            .hasSize(4)
            .containsExactlyInAnyOrder(
                Map.entry("host-1:6432", "jdbc:postgresql://host-1:6432/db_name?ssl=true&sslmode=require"),
                Map.entry("host-2:6432", "jdbc:postgresql://host-2:6432/db_name?ssl=true&sslmode=require"),
                Map.entry("host-3:6432", "jdbc:postgresql://host-3:6432/db_name?ssl=true&sslmode=require"),
                Map.entry("host-4:6432", "jdbc:postgresql://host-4:6432/db_name?ssl=true&sslmode=require"))
            .isUnmodifiable();
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void extractNamesAndUrlsForEachHostWithInvalidUrl() {
        assertThatThrownBy(() -> PARSER.extractNameWithPortAndUrlForEachHost(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("pgUrl cannot be null");
        assertThatThrownBy(() -> PARSER.extractNameWithPortAndUrlForEachHost(""))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot be blank");
        assertThatThrownBy(() -> PARSER.extractNameWithPortAndUrlForEachHost("host-name:5432"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
    }

    @Test
    void extractNamesAndUrlsForDeprecatedMaster() {
        assertThat(PARSER.extractNameWithPortAndUrlForEachHost(
            "jdbc:postgresql://host-1:6432,host-2:6432,host-3:6432,host-4:6432/db_name?targetServerType=master&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require"))
            .hasSize(4)
            .containsExactlyInAnyOrder(
                Map.entry("host-1:6432", "jdbc:postgresql://host-1:6432/db_name?targetServerType=any&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require"),
                Map.entry("host-2:6432", "jdbc:postgresql://host-2:6432/db_name?targetServerType=any&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require"),
                Map.entry("host-3:6432", "jdbc:postgresql://host-3:6432/db_name?targetServerType=any&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require"),
                Map.entry("host-4:6432", "jdbc:postgresql://host-4:6432/db_name?targetServerType=any&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require"))
            .isUnmodifiable();
    }

    @Test
    void extractNamesAndUrlsForPrimary() {
        assertThat(PARSER.extractNameWithPortAndUrlForEachHost(
            "jdbc:postgresql://host-1:6432,host-2:6432,host-3:6432,host-4:6432/db_name?targetServerType=primary&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require"))
            .hasSize(4)
            .containsExactlyInAnyOrder(
                Map.entry("host-1:6432", "jdbc:postgresql://host-1:6432/db_name?targetServerType=any&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require"),
                Map.entry("host-2:6432", "jdbc:postgresql://host-2:6432/db_name?targetServerType=any&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require"),
                Map.entry("host-3:6432", "jdbc:postgresql://host-3:6432/db_name?targetServerType=any&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require"),
                Map.entry("host-4:6432", "jdbc:postgresql://host-4:6432/db_name?targetServerType=any&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require"))
            .isUnmodifiable();
    }

    @Test
    void extractHostNames() {
        assertThat(PARSER.extractHostNames("jdbc:postgresql://host-1:6432,host-2:6432,host-3:6432,host-4:6432/db_name?ssl=true&sslmode=require"))
            .hasSize(4)
            .containsExactly(Map.entry("host-1", 6432), Map.entry("host-2", 6432), Map.entry("host-3", 6432), Map.entry("host-4", 6432))
            .isUnmodifiable();
    }

    @Test
    void extractHostNamesWithIncompleteUrl() {
        assertThat(PARSER.extractHostNames("jdbc:postgresql://host-1:6432,host-2:6432,host-3:6432,host-4:6432"))
            .hasSize(4)
            .containsExactly(Map.entry("host-1", 6432), Map.entry("host-2", 6432), Map.entry("host-3", 6432), Map.entry("host-4", 6432))
            .isUnmodifiable();
    }

    @Test
    void shouldUseDefaultPortForHostWithoutPort() {
        assertThat(PARSER.extractHostNames("jdbc:postgresql://host-1,host-2:6432/db_name"))
            .containsExactly(Map.entry("host-1", 5432), Map.entry("host-2", 6432));
        assertThat(PARSER.extractNameWithPortAndUrlForEachHost("jdbc:postgresql://host-1/db_name"))
            .containsExactly(Map.entry("host-1:5432", "jdbc:postgresql://host-1:5432/db_name"));
    }

    @Test
    void extractHostNamesWithDuplicatesInUrl() {
        assertThat(PARSER.extractHostNames("jdbc:postgresql://host-1:6432,host-1:6432,host-1:6432,host-2:6432"))
            .hasSize(2)
            .containsExactly(Map.entry("host-1", 6432), Map.entry("host-2", 6432))
            .isUnmodifiable();
    }

    @Test
    void extractHostNamesWithoutHosts() {
        assertThatThrownBy(() -> PARSER.extractHostNames("jdbc:postgresql://"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl must contain at least one host");
        assertThatThrownBy(() -> PARSER.extractHostNames("jdbc:postgresql:///db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl must contain at least one host");
    }

    @Test
    void extractHostNamesWithInvalidHosts() {
        assertThatThrownBy(() -> PARSER.extractHostNames("jdbc:postgresql://host-1:6432,,host-2:6432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot contain an empty host");
        assertThatThrownBy(() -> PARSER.extractHostNames("jdbc:postgresql://host-1:6432,/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot contain an empty host");
        assertThatThrownBy(() -> PARSER.extractHostNames("jdbc:postgresql://host-1:/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl contains an invalid host: the expected format is host:port");
        assertThatThrownBy(() -> PARSER.extractHostNames("jdbc:postgresql://host-1:port/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl contains an invalid host: the expected format is host:port");
        assertThatThrownBy(() -> PARSER.extractHostNames("jdbc:postgresql://host-1:654321/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl contains an invalid host: the expected format is host:port");
        assertThatThrownBy(() -> PARSER.extractHostNames("jdbc:postgresql://[::1]:5432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl contains an invalid host: the expected format is host:port");
    }

    @Test
    void parametersMayContainSlashesAndAtSigns() {
        final String pgUrl = "jdbc:postgresql://host-1:6432/db_name?sslrootcert=/home/user@corp/root.crt&targetServerType=primary";
        assertThat(PARSER.extractHostNames(pgUrl))
            .containsExactly(Map.entry("host-1", 6432));
        assertThat(PARSER.extractNameWithPortAndUrlForEachHost(pgUrl))
            .containsExactly(Map.entry("host-1:6432", "jdbc:postgresql://host-1:6432/db_name?sslrootcert=/home/user@corp/root.crt&targetServerType=any"));
        assertThat(PARSER.maskCredentials(pgUrl))
            .isEqualTo(pgUrl);
        assertThat(PARSER.extractDatabaseName(pgUrl))
            .isEqualTo("/db_name");
        assertThat(PARSER.extractHostNames("jdbc:postgresql://host-1:6432?ssl=true"))
            .containsExactly(Map.entry("host-1", 6432));
    }

    @Test
    void hashSignIsNotFragment() {
        assertThat(PARSER.extractDatabaseName("jdbc:postgresql://host-1:6432/db#name?ssl=true"))
            .isEqualTo("/db#name");
        assertThat(JdbcPgUrlParser.buildCommonUrlToPrimary("jdbc:postgresql://host-1:6432/db#name", "jdbc:postgresql://host-2:6432/db#name"))
            .isEqualTo("jdbc:postgresql://host-1:6432,host-2:6432/db#name?connectTimeout=1&hostRecheckSeconds=2&socketTimeout=600&targetServerType=primary");
        assertThatThrownBy(() -> PARSER.extractHostNames("jdbc:postgresql://host-1:6432#fragment"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl contains an invalid host: the expected format is host:port");
    }

    @Test
    void shouldRejectCredentials() {
        assertThatThrownBy(() -> PARSER.extractHostNames("jdbc:postgresql://user:password@host-1:5432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot contain credentials");
        assertThatThrownBy(() -> PARSER.extractNameWithPortAndUrlForEachHost("jdbc:postgresql://@host-1:5432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot contain credentials");
    }

    @Test
    void maskCredentials() {
        assertThat(JdbcPgUrlParser.maskCredentials("jdbc:postgresql://host-1:5432/db_name?email=a@b&passwordless=1"))
            .isEqualTo("jdbc:postgresql://host-1:5432/db_name?email=a@b&passwordless=1");
        assertThat(JdbcPgUrlParser.maskCredentials("jdbc:postgresql://host-1:5432"))
            .isEqualTo("jdbc:postgresql://host-1:5432");
        assertThat(JdbcPgUrlParser.maskCredentials("jdbc:postgresql://user@host-1:5432/db_name"))
            .isEqualTo("jdbc:postgresql://*****@host-1:5432/db_name");
        assertThat(JdbcPgUrlParser.maskCredentials("jdbc:postgresql://host-1:5432/db_name?password=secret&user=x"))
            .isEqualTo("jdbc:postgresql://host-1:5432/db_name?password=*****&user=x");
        assertThat(JdbcPgUrlParser.maskCredentials("jdbc:postgresql://host-1,host-2/db_name?user=x&password=secret&sslpassword=secret&ssl=true"))
            .isEqualTo("jdbc:postgresql://host-1,host-2/db_name?user=x&password=*****&sslpassword=*****&ssl=true");
        assertThat(JdbcPgUrlParser.maskCredentials("jdbc:postgresql://host-1?user=x&password=ab#c/d?e=f@g"))
            .isEqualTo("jdbc:postgresql://host-1?user=x&password=*****");
        assertThatThrownBy(() -> JdbcPgUrlParser.maskCredentials("r2dbc:postgresql://user@host-1:5432/db_name"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void extractHostNamesWithInvalidUrl() {
        assertThatThrownBy(() -> PARSER.extractHostNames(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("pgUrl cannot be null");
        assertThatThrownBy(() -> PARSER.extractHostNames(""))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot be blank");
        assertThatThrownBy(() -> PARSER.extractHostNames("host-name:5432"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
        assertThatThrownBy(() -> PARSER.extractHostNames("jdbc:postgresql:/"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
    }

    @Test
    void isReplicaUrl() {
        assertThat(PARSER.isReplicaUrl("jdbc:postgresql://host-1:6432/db_name?targetServerType=primary&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require")).isFalse();
        assertThat(PARSER.isReplicaUrl("jdbc:postgresql://host-1:6432/db_name?targetServerType=master&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require")).isFalse();
        assertThat(PARSER.isReplicaUrl("jdbc:postgresql://host-1:6432/db_name?targetServerType=any&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require")).isFalse();
        assertThat(
            PARSER.isReplicaUrl("jdbc:postgresql://host-1:6432/db_name?targetServerType=preferSlave&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require")).isFalse();
        assertThat(PARSER.isReplicaUrl(
            "jdbc:postgresql://host-1:6432/db_name?targetServerType=preferSecondary&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require")).isFalse();
        assertThat(PARSER.isReplicaUrl("jdbc:postgresql://host-1:6432/db_name?targetServerType=slave&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require")).isTrue();
        assertThat(PARSER.isReplicaUrl("jdbc:postgresql://host-1:6432/db_name?targetServerType=secondary&ssl=true&prepareThreshold=0&preparedStatementCacheQueries=0&sslmode=require")).isTrue();
    }

    @Test
    void withPrimaryTargetServerType() {
        assertThat(PARSER.withPrimaryTargetServerType("jdbc:postgresql://host-1:6432/db_name?ssl=true&&targetServerType=secondary&sslmode=require"))
            .isEqualTo("jdbc:postgresql://host-1:6432/db_name?ssl=true&sslmode=require&targetServerType=primary");
        assertThat(PARSER.withPrimaryTargetServerType("jdbc:postgresql://host-1:6432/db#name?targetServerType=primary"))
            .as("JDBC URLs have no fragment")
            .isEqualTo("jdbc:postgresql://host-1:6432/db#name?targetServerType=primary");
        assertThat(PARSER.withPrimaryTargetServerType("jdbc:postgresql://host-1:6432/db_name"))
            .isEqualTo("jdbc:postgresql://host-1:6432/db_name?targetServerType=primary");
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void isReplicaUrlWithInvalidUrl() {
        assertThatThrownBy(() -> PARSER.isReplicaUrl(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("pgUrl cannot be null");
        assertThatThrownBy(() -> PARSER.isReplicaUrl(""))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl cannot be blank");
        assertThatThrownBy(() -> PARSER.isReplicaUrl("host-name:5432"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrl has invalid format");
    }

    @Test
    void extractDatabaseNameShouldWork() {
        assertThat(PARSER.extractDatabaseName("jdbc:postgresql://host:5432/db1?param=1"))
            .isEqualTo("/db1");

        assertThat(PARSER.extractDatabaseName("jdbc:postgresql://host:5432/db2?"))
            .isEqualTo("/db2");

        assertThat(PARSER.extractDatabaseName("jdbc:postgresql://host:5432/d"))
            .isEqualTo("/d");

        assertThatThrownBy(() -> PARSER.extractDatabaseName("jdbc:postgresql://host:5432/?"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrls contains a connection string without a database name: jdbc:postgresql://host:5432/?");
        assertThatThrownBy(() -> PARSER.extractDatabaseName("jdbc:postgresql://host:5432?ssl=true"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrls contains a connection string without a database name: jdbc:postgresql://host:5432?ssl=true");
        assertThatThrownBy(() -> PARSER.extractDatabaseName("jdbc:postgresql://host:5432"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrls contains a connection string without a database name: jdbc:postgresql://host:5432");
    }

    @Test
    void constructUrlParametersShouldAddDefaultValues() {
        assertThat(PARSER.constructUrlParameters(Map.of()))
            .isEqualTo("?connectTimeout=1&hostRecheckSeconds=2&socketTimeout=600&targetServerType=primary");

        assertThat(PARSER.constructUrlParameters(
            Map.ofEntries(
                Map.entry("connectTimeout", "10"))))
            .isEqualTo("?connectTimeout=10&hostRecheckSeconds=2&socketTimeout=600&targetServerType=primary");

        assertThat(PARSER.constructUrlParameters(
            Map.ofEntries(
                Map.entry("targetServerType", "any"),
                Map.entry("readOnly", "true"))))
            .isEqualTo("?connectTimeout=1&hostRecheckSeconds=2&readOnly=true&socketTimeout=600&targetServerType=any");
    }

    @Test
    void buildCommonUrlToPrimaryWithTwoUrls() {
        assertThat(JdbcPgUrlParser.buildCommonUrlToPrimary("jdbc:postgresql://host:5432/db1", "jdbc:postgresql://host:6432/db1"))
            .isEqualTo("jdbc:postgresql://host:5432,host:6432/db1?connectTimeout=1&hostRecheckSeconds=2&socketTimeout=600&targetServerType=primary");
    }

    @Test
    void buildCommonUrlToPrimaryWithSeveralUrls() {
        assertThat(JdbcPgUrlParser.buildCommonUrlToPrimary(Set.of("jdbc:postgresql://host2:5432/db1", "jdbc:postgresql://host:5432/db1", "jdbc:postgresql://host:6432/db1")))
            .isEqualTo("jdbc:postgresql://host2:5432,host:5432,host:6432/db1?connectTimeout=1&hostRecheckSeconds=2&socketTimeout=600&targetServerType=primary");

        assertThat(JdbcPgUrlParser.buildCommonUrlToPrimary("jdbc:postgresql://host2:5432/db1", "jdbc:postgresql://host:5432/db1", "jdbc:postgresql://host:6432/db1",
            "jdbc:postgresql://host:5432/db1"))
            .isEqualTo("jdbc:postgresql://host2:5432,host:5432,host:6432/db1?connectTimeout=1&hostRecheckSeconds=2&socketTimeout=600&targetServerType=primary");

        assertThat(JdbcPgUrlParser.buildCommonUrlToPrimary(Set.of("jdbc:postgresql://host2:5432/db1", "jdbc:postgresql://host:5432/db1", "jdbc:postgresql://host:6432/db1"),
            Map.ofEntries(
                Map.entry("targetServerType", "secondary"),
                Map.entry("readOnly", "true"))))
            .isEqualTo("jdbc:postgresql://host2:5432,host:5432,host:6432/db1?connectTimeout=1&hostRecheckSeconds=2&readOnly=true&socketTimeout=600&targetServerType=secondary");
    }

    @Test
    void buildCommonUrlToPrimaryWithInvalidUrls() {
        final Set<String> emptyUrls = Set.of();
        assertThatThrownBy(() -> JdbcPgUrlParser.buildCommonUrlToPrimary(emptyUrls))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("pgUrls cannot be empty");
        assertThatThrownBy(() -> JdbcPgUrlParser.buildCommonUrlToPrimary("jdbc:postgresql://host:5432", "jdbc:postgresql://host:6432"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageStartingWith("pgUrls contains a connection string without a database name: jdbc:postgresql://host:");
    }
}
