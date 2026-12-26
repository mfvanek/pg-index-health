/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection;

import io.github.mfvanek.pg.connection.exception.PgSqlException;
import io.github.mfvanek.pg.connection.fixtures.support.LogsCaptor;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.logging.Level;
import java.util.logging.LogRecord;

import static io.github.mfvanek.pg.connection.support.PgConnectionMocks.connectionTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("fast")
class PrimaryHostFinderTest {

    private static final String URL_WITH_MULTIPLE_HOSTS = "jdbc:postgresql://host-2:5432,host-1:5432/db?targetServerType=primary";

    @Test
    void privateConstructor() {
        assertThatThrownBy(() -> TestUtils.invokePrivateConstructor(PrimaryHostFinder.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void findPrimaryHostShouldValidateArguments() {
        assertThatThrownBy(() -> PrimaryHostFinder.findPrimaryHost(URL_WITH_MULTIPLE_HOSTS, "user", "password", null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("hostConnector cannot be null");
    }

    @Test
    void findPrimaryHostShouldCheckHostsOneByOne() {
        final List<String> checkedUrls = new ArrayList<>();
        final PrimaryHostFinder.HostConnector hostConnector = (host, userName, password, check) -> {
            assertThat(userName).isEqualTo("user");
            assertThat(password).isEqualTo("password");
            checkedUrls.add(host.getPgUrl());
            // host-1 is a replica, host-2 is the primary
            return check.test(connectionTo(host.getPgUrl(), "host-2".equals(host.getName())));
        };
        assertThat(PrimaryHostFinder.findPrimaryHost(URL_WITH_MULTIPLE_HOSTS, "user", "password", hostConnector))
            .isEqualTo(PgHostImpl.ofUrl("jdbc:postgresql://host-2:5432/db"));
        assertThat(checkedUrls)
            .as("with targetServerType=primary a driver would refuse to connect to the replica")
            .containsExactly(
                "jdbc:postgresql://host-1:5432/db?targetServerType=any",
                "jdbc:postgresql://host-2:5432/db?targetServerType=any");
    }

    @Test
    void findPrimaryHostShouldPreferHostThatAcceptsWrites() {
        // After a failover host-1 is the read-only former primary, and host-2 is the new one
        final PrimaryHostFinder.HostConnector afterFailover = (host, userName, password, check) ->
            check.test(connectionTo(host.getPgUrl(), true, "host-1".equals(host.getName())));
        assertThat(PrimaryHostFinder.findPrimaryHost(URL_WITH_MULTIPLE_HOSTS, "user", "password", afterFailover))
            .isEqualTo(PgHostImpl.ofUrl("jdbc:postgresql://host-2:5432/db"));

        final PrimaryHostFinder.HostConnector readOnlyHosts = (host, userName, password, check) -> check.test(connectionTo(host.getPgUrl(), true, true));
        assertThat(PrimaryHostFinder.findPrimaryHost(URL_WITH_MULTIPLE_HOSTS, "user", "password", readOnlyHosts))
            .as("the only primary may be read-only, e.g. for maintenance")
            .isEqualTo(PgHostImpl.ofUrl("jdbc:postgresql://host-1:5432/db"));
    }

    @Test
    void findPrimaryHostShouldSkipHostsThatCannotBeConnectedTo() {
        final PrimaryHostFinder.HostConnector hostConnector = (host, userName, password, check) -> {
            // Not only driver errors: a host that does not answer in time fails with a timeout of the driver and is skipped too
            if ("host-1".equals(host.getName())) {
                throw new IllegalStateException("Timeout on blocking read for 10000000000 NANOSECONDS");
            }
            return check.test(connectionTo(host.getPgUrl(), true));
        };
        try (LogsCaptor logsCaptor = new LogsCaptor(PrimaryHostFinder.class, Level.WARNING)) {
            assertThat(PrimaryHostFinder.findPrimaryHost(URL_WITH_MULTIPLE_HOSTS, "user", "password", hostConnector))
                .isEqualTo(PgHostImpl.ofUrl("jdbc:postgresql://host-2:5432/db"));
            assertThat(logsCaptor.getLogs())
                .singleElement()
                .satisfies(r -> assertThat(r.getMessage()).isEqualTo("Host host-1:5432 is skipped: it cannot be connected to"))
                .extracting(LogRecord::getThrown)
                .isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    void findPrimaryHostShouldFailWithoutPrimary() {
        final PrimaryHostFinder.HostConnector unavailableHosts = (host, userName, password, check) -> {
            throw new PgSqlException("Connection to " + host.getName() + " refused", "08001", new SQLException("Connection refused"));
        };
        assertThatThrownBy(() -> PrimaryHostFinder.findPrimaryHost(URL_WITH_MULTIPLE_HOSTS, "user", "password", unavailableHosts))
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("Primary host not found among [host-1:5432, host-2:5432]")
            .satisfies(e -> assertThat(e.getSuppressed())
                .extracting(Throwable::getMessage)
                .containsExactly("Connection to host-1 refused", "Connection to host-2 refused"));

        final PrimaryHostFinder.HostConnector replicas = (host, userName, password, check) -> check.test(connectionTo(host.getPgUrl(), false));
        assertThatThrownBy(() -> PrimaryHostFinder.findPrimaryHost(URL_WITH_MULTIPLE_HOSTS, "user", "password", replicas))
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("Primary host not found among [host-1:5432, host-2:5432]")
            .satisfies(e -> assertThat(e.getSuppressed()).isEmpty());

        // Hosts of a connection string to replicas cannot be primary: no query is executed
        final PrimaryHostFinder.HostConnector connectorWithoutQueries = (host, userName, password, check) -> check.test(connectionTo(host.getPgUrl()));
        assertThatThrownBy(() -> PrimaryHostFinder.findPrimaryHost("jdbc:postgresql://host-1:5432,host-2:5432/db?targetServerType=secondary",
            "user", "password", connectorWithoutQueries))
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("Primary host not found among [host-1:5432, host-2:5432]");
    }
}
