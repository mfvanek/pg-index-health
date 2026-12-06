/**
 * Defines the {@code io.github.mfvanek.pg.health.logger} module, which logs the results of database checks.
 * <p>
 * The module runs checks on a PostgreSQL cluster and outputs a summary of the results,
 * taking the configured exclusions into account.
 */
module io.github.mfvanek.pg.health.logger {
    requires org.jspecify;
    requires io.github.mfvanek.pg.model;
    requires io.github.mfvanek.pg.connection;
    requires io.github.mfvanek.pg.core;
    requires io.github.mfvanek.pg.health;
    requires java.logging;
    requires java.sql;

    exports io.github.mfvanek.pg.health.logger;
}
