/**
 * Defines the {@code io.github.mfvanek.pg.generator} module, which generates SQL migrations from check results.
 * <p>
 * The module provides generators of corrective migrations (for example, indexes covering foreign keys)
 * and options to customize the generated SQL.
 */
module io.github.mfvanek.pg.generator {
    requires org.jspecify;
    requires io.github.mfvanek.pg.model;
    requires java.logging;

    exports io.github.mfvanek.pg.generator;
    exports io.github.mfvanek.pg.generator.utils;
}
