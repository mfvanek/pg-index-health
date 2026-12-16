/**
 * Defines the {@code io.github.mfvanek.pg.connection.jdbc} module, a JDBC implementation of connections to PostgreSQL hosts.
 * <p>
 * The module provides a {@code PgConnection} on top of a {@code javax.sql.DataSource}, a factory for creating it
 * with an Apache Commons DBCP2 connection pool and an adapter of a JDBC {@code ResultSet} to {@code DbRow}.
 */
module io.github.mfvanek.pg.connection.jdbc {
    requires transitive io.github.mfvanek.pg.connection;
    requires transitive java.sql;
    requires org.jspecify;
    requires io.github.mfvanek.pg.model;
    requires java.logging;
    requires org.apache.commons.dbcp2;

    exports io.github.mfvanek.pg.connection.jdbc;
    exports io.github.mfvanek.pg.connection.jdbc.factory;
}
