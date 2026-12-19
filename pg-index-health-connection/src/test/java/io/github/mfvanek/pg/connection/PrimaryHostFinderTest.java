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

import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import static io.github.mfvanek.pg.connection.support.PgConnectionMocks.connectionTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("fast")
class PrimaryHostFinderTest {

    private static final String URL_WITH_MULTIPLE_HOSTS = "jdbc:postgresql://host-2:5432,host-1:5432/db?targetServerType=primary";
    private static final PrimaryHostFinder.HostConnector UNUSED_CONNECTOR = (host, pgUrl, userName, password, check) -> {
        throw new AssertionError("no connection is expected");
    };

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
        assertThatThrownBy(() -> PrimaryHostFinder.findPrimaryHost(URL_WITH_MULTIPLE_HOSTS, null, "password", UNUSED_CONNECTOR))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("userName and password are required for a connection string with several hosts");
        assertThatThrownBy(() -> PrimaryHostFinder.findPrimaryHost(URL_WITH_MULTIPLE_HOSTS, "user", null, UNUSED_CONNECTOR))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("userName and password are required for a connection string with several hosts");
    }

    @Test
    void findPrimaryHostShouldCheckHostsOneByOne() {
        final List<String> checkedUrls = new ArrayList<>();
        final PrimaryHostFinder.HostConnector hostConnector = (host, pgUrl, userName, password, check) -> {
            assertThat(userName).isEqualTo("user");
            assertThat(password).isEqualTo("password");
            checkedUrls.add(pgUrl);
            // host-1 is a replica, host-2 is the primary
            return check.test(connectionTo(pgUrl, "host-2".equals(host.getName())));
        };
        assertThat(PrimaryHostFinder.findPrimaryHost(URL_WITH_MULTIPLE_HOSTS, "user", "password", hostConnector))
            .isEqualTo(PgHostImpl.ofUrl("jdbc:postgresql://host-2:5432/db"));
        assertThat(checkedUrls)
            .containsExactly(
                "jdbc:postgresql://host-1:5432/db?targetServerType=any",
                "jdbc:postgresql://host-2:5432/db?targetServerType=any");
    }

    @Test
    void findPrimaryHostShouldFailWithoutPrimary() {
        final PrimaryHostFinder.HostConnector hostConnector = (host, pgUrl, userName, password, check) -> check.test(connectionTo(pgUrl, false));
        assertThatThrownBy(() -> PrimaryHostFinder.findPrimaryHost(URL_WITH_MULTIPLE_HOSTS, "user", "password", hostConnector))
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("Primary host not found among [host-1:5432, host-2:5432]");

        // Hosts of a connection string to replicas cannot be primary: no query is executed
        final PrimaryHostFinder.HostConnector connectorWithoutQueries = (host, pgUrl, userName, password, check) -> check.test(connectionTo(pgUrl));
        assertThatThrownBy(() -> PrimaryHostFinder.findPrimaryHost("jdbc:postgresql://host-1:5432,host-2:5432/db?targetServerType=secondary",
            "user", "password", connectorWithoutQueries))
            .isInstanceOf(NoSuchElementException.class)
            .hasMessage("Primary host not found among [host-1:5432, host-2:5432]");
    }

    @Test
    void requirePrimary() {
        final PgConnection primary = connectionTo("jdbc:postgresql://host-1:5432/db", true);
        assertThat(PrimaryHostFinder.requirePrimary(primary))
            .isSameAs(primary);

        final PgConnection replica = connectionTo("jdbc:postgresql://host-2:6432/db", false);
        assertThatThrownBy(() -> PrimaryHostFinder.requirePrimary(replica))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("pgConnection does not connect to the primary host host-2:6432");
    }
}
