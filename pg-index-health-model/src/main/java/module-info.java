/**
 * Defines the {@code io.github.mfvanek.pg.model} module, which contains the domain model of pg-index-health.
 * <p>
 * The module provides immutable representations of PostgreSQL database objects (tables, indexes, columns,
 * constraints, sequences, functions, etc.), predicates for filtering them, and validation utilities.
 */
module io.github.mfvanek.pg.model {
    requires org.jspecify;

    exports io.github.mfvanek.pg.model.annotations;
    exports io.github.mfvanek.pg.model.bloat;
    exports io.github.mfvanek.pg.model.column;
    exports io.github.mfvanek.pg.model.constraint;
    exports io.github.mfvanek.pg.model.context;
    exports io.github.mfvanek.pg.model.dbobject;
    exports io.github.mfvanek.pg.model.function;
    exports io.github.mfvanek.pg.model.index;
    exports io.github.mfvanek.pg.model.predicates;
    exports io.github.mfvanek.pg.model.sequence;
    exports io.github.mfvanek.pg.model.settings;
    exports io.github.mfvanek.pg.model.table;
    exports io.github.mfvanek.pg.model.units;
    exports io.github.mfvanek.pg.model.validation;
}
