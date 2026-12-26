/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.connection.support;

import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.query.DbRow;
import io.github.mfvanek.pg.connection.query.DbRowExtractor;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class PgConnectionMocks {

    private PgConnectionMocks() {
        throw new UnsupportedOperationException();
    }

    // a connection to the host from the given url; it does not execute queries
    public static PgConnection connectionTo(final String pgUrl) {
        final PgConnection pgConnection = mock(PgConnection.class);
        when(pgConnection.getHost()).thenReturn(PgHostImpl.ofUrl(pgUrl));
        return pgConnection;
    }

    // a connection to the host from the given url
    // that answers the primary detection query with the given value
    public static PgConnection connectionTo(final String pgUrl, final boolean primary) {
        return connectionTo(pgUrl, primary, false);
    }

    // the same for a host that may be read-only, e.g. the former primary after a failover
    public static PgConnection connectionTo(final String pgUrl, final boolean primary, final boolean readOnly) {
        final PgConnection pgConnection = connectionTo(pgUrl);
        final DbRow row = mock(DbRow.class);
        when(row.getBoolean("is_primary")).thenReturn(primary);
        when(row.getBoolean("is_read_only")).thenReturn(readOnly);
        when(pgConnection.executeQuery(any(), any(), any(), any()))
            .thenAnswer(invocation -> List.of(invocation.<DbRowExtractor<Boolean>>getArgument(2).extractData(row)));
        return pgConnection;
    }
}
