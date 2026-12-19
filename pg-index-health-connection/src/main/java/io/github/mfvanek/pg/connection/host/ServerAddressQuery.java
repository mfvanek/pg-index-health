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

import io.github.mfvanek.pg.connection.query.DbRowExtractor;

import java.util.Objects;

/**
 * A query that obtains the address of the host from the database itself.
 * <p>
 * It is used when a connection string does not point to a single real host
 * (e.g. a Testcontainers URL or a URL with several hosts).
 * The address is taken from {@code inet_server_addr()} and {@code inet_server_port()}: it is the address on the server side of the connection
 * (e.g. the address of a container inside the Docker network). For a Unix-domain socket or the IPv6 loopback address {@code ::1}
 * the host is {@code localhost}; for a Unix-domain socket the port is taken from the {@code port} setting of the server.
 * Other IPv6 addresses are not supported, as well as in connection strings.
 *
 * @author Ivan Vakhrushev
 * @since 0.61.0
 */
public final class ServerAddressQuery {

    /**
     * The SQL query that returns the host name, the server address, the port and the database name.
     * It has no parameters.
     */
    public static final String SQL = """
        select
            case
                when family(inet_server_addr()) = 4 then host(inet_server_addr())
                when inet_server_addr() is null or inet_server_addr() = '::1'::inet then 'localhost'
            end as host_name,
            host(inet_server_addr()) as server_address,
            coalesce(inet_server_port(), current_setting('port')::integer)::bigint as port,
            current_database()::text as database_name""";

    private ServerAddressQuery() {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates an extractor that builds a connection string to the host from a row of the {@link #SQL} query.
     *
     * @param urlHeader the header of the connection string, e.g. {@link JdbcPgUrlParser#URL_HEADER} or {@link R2dbcPgUrlParser#URL_HEADER};
     *                  must not be null
     * @return an extractor that returns a connection string in the format {@code urlHeader + host:port/database}
     *     and throws {@link IllegalStateException} if the server address is an IPv6 address other than {@code ::1}
     */
    public static DbRowExtractor<String> urlExtractor(final String urlHeader) {
        Objects.requireNonNull(urlHeader, "urlHeader cannot be null");
        return row -> {
            final String hostName = row.getObject("host_name", String.class);
            if (hostName == null) {
                // Connection strings with IPv6 addresses are not supported
                throw new IllegalStateException("Server address " + row.getString("server_address") +
                    " is not supported: pass a connection string with the host name");
            }
            return urlHeader + hostName + ':' + row.getLong("port") + '/' + row.getString("database_name");
        };
    }
}
