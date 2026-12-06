/**
 * Defines the {@code io.github.mfvanek.pg.model.jackson3} module, which serializes the pg-index-health domain model to and from JSON with Jackson 3.
 * <p>
 * The module registers {@link io.github.mfvanek.pg.model.jackson3.PgIndexHealthModelModule} as a {@code JacksonModule} service.
 */
module io.github.mfvanek.pg.model.jackson3 {

    requires org.jspecify;
    requires io.github.mfvanek.pg.model;
    requires tools.jackson.core;
    requires transitive tools.jackson.databind;

    exports io.github.mfvanek.pg.model.jackson3;

    provides tools.jackson.databind.JacksonModule with
        io.github.mfvanek.pg.model.jackson3.PgIndexHealthModelModule;
}
