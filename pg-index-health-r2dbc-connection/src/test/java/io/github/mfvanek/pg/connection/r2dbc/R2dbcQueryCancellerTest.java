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

import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import io.r2dbc.postgresql.api.PostgresqlConnection;
import io.r2dbc.spi.Connection;
import io.r2dbc.spi.Wrapped;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

@Tag("fast")
class R2dbcQueryCancellerTest {

    @Test
    void privateConstructor() {
        assertThatThrownBy(() -> TestUtils.invokePrivateConstructor(R2dbcQueryCanceller.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldCloseConnectionAfterCancelRequest() {
        final List<String> events = new ArrayList<>();
        final PostgresqlConnection physicalConnection = mock(PostgresqlConnection.class);
        // Mono.delay() must be created inside withVirtualTime(). The second cancel request is never answered
        when(physicalConnection.cancelRequest())
            .thenAnswer(invocation -> Mono.delay(Duration.ofSeconds(4L)).then(Mono.fromRunnable(() -> events.add("cancelled"))))
            .thenReturn(Mono.never());
        // Without a pool, only the wrapper knows how to close the connection
        doReturn(Mono.fromRunnable(() -> events.add("closed without the wrapper"))).when(physicalConnection).close();
        final Connection wrapper = mock(Connection.class, withSettings().extraInterfaces(Wrapped.class));
        doReturn(physicalConnection).when((Wrapped<?>) wrapper).unwrap();
        doReturn(Mono.fromRunnable(() -> events.add("closed"))).when(wrapper).close();

        StepVerifier.withVirtualTime(() -> R2dbcQueryCanceller.cancelAndClose(wrapper))
            .thenAwait(Duration.ofSeconds(4L))
            .expectComplete()
            .verify(Duration.ofSeconds(10L));
        assertThat(events)
            .containsExactly("cancelled", "closed");

        StepVerifier.withVirtualTime(() -> R2dbcQueryCanceller.cancelAndClose(wrapper))
            .expectSubscription()
            .expectNoEvent(Duration.ofSeconds(4L))
            .thenAwait(Duration.ofSeconds(1L))
            .expectError(TimeoutException.class)
            .verify(Duration.ofSeconds(10L));
        assertThat(events)
            .containsExactly("cancelled", "closed", "closed");
    }
}
