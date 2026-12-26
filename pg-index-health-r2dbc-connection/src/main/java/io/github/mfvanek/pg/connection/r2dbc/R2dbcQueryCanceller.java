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

import io.r2dbc.pool.ConnectionPool;
import io.r2dbc.postgresql.api.PostgresqlConnection;
import io.r2dbc.spi.Connection;
import io.r2dbc.spi.Wrapped;
import org.jspecify.annotations.Nullable;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Cancels a timed out query on the server and closes the connection that executed it.
 * <p>
 * This is the only class that uses the classes of the R2DBC driver. The application may have no access to them,
 * e.g. when the library is on the module path and the driver is on the class path: then a {@link LinkageError} is thrown.
 */
final class R2dbcQueryCanceller {

    private static final Duration CANCEL_TIMEOUT = Duration.ofSeconds(5L);

    private R2dbcQueryCanceller() {
        throw new UnsupportedOperationException();
    }

    static Publisher<Void> cancelAndClose(final Connection connection) {
        boolean pooled = false;
        Connection target = connection;
        Connection next = unwrap(connection);
        while (next != null) {
            if (isShared(target)) {
                // The server cancels whatever the connection is executing: it may already be a query of the application.
                // The physical connection must stay open as well: nobody would open a shared connection again
                return connection.close();
            }
            pooled |= isPooled(target);
            target = next;
            next = unwrap(target);
        }
        if (target instanceof final PostgresqlConnection physicalConnection) {
            // Not at the same time: a connection pooler (e.g. PgBouncer) cannot cancel a query of a client that has already disconnected
            return Flux.concatDelayError(physicalConnection.cancelRequest().timeout(CANCEL_TIMEOUT), close(connection, physicalConnection, pooled));
        }
        return connection.close();
    }

    private static Publisher<Void> close(final Connection connection, final PostgresqlConnection physicalConnection, final boolean pooled) {
        if (pooled) {
            // The server may still be executing the query, so the pool must not give this connection out again: it removes a closed connection
            return Mono.whenDelayError(physicalConnection.close(), connection.close());
        }
        return connection.close();
    }

    @Nullable
    private static Connection unwrap(final Connection connection) {
        // Not unwrap(Class): the connection of TransactionAwareConnectionFactoryProxy from Spring ignores its argument
        return connection instanceof final Wrapped<?> wrapped && wrapped.unwrap() instanceof final Connection target ? target : null;
    }

    private static boolean isShared(final Connection connection) {
        // SingleConnectionFactory from Spring wraps the connection in a proxy that ignores closing: it returns an empty publisher
        return Mono.empty().equals(connection.close());
    }

    private static boolean isPooled(final Connection connection) {
        // The class of a pooled connection is not public
        return ConnectionPool.class.getPackageName().equals(connection.getClass().getPackageName());
    }
}
