/**
 * Defines the {@code io.github.mfvanek.pg.health} module, which contains database checks executed on all hosts in a PostgreSQL cluster.
 * <p>
 * The module provides cluster-level checks that aggregate the results of host-level checks,
 * and management of database statistics across the cluster.
 */
module io.github.mfvanek.pg.health {
    requires org.jspecify;
    requires io.github.mfvanek.pg.model;
    requires io.github.mfvanek.pg.connection;
    requires io.github.mfvanek.pg.core;
    requires java.logging;
    requires java.sql;

    exports io.github.mfvanek.pg.health.checks.common;
    exports io.github.mfvanek.pg.health.checks.cluster;
    exports io.github.mfvanek.pg.health.checks.management;
    exports io.github.mfvanek.pg.health.utils;
}
