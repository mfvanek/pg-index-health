/**
 * Defines the {@code io.github.mfvanek.pg.connection} module, which manages connections to PostgreSQL hosts and clusters.
 * <p>
 * The module provides driver-agnostic abstractions: connections to a single host and to a high-availability cluster,
 * factories for creating them, host abstractions, query execution contracts and connection-related exceptions.
 * Driver-specific implementations live in separate modules.
 */
module io.github.mfvanek.pg.connection {
    requires org.jspecify;
    requires io.github.mfvanek.pg.model;
    requires java.logging;

    exports io.github.mfvanek.pg.connection;
    exports io.github.mfvanek.pg.connection.factory;
    exports io.github.mfvanek.pg.connection.host;
    exports io.github.mfvanek.pg.connection.exception;
    exports io.github.mfvanek.pg.connection.query;
}
