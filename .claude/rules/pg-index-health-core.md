# pg-index-health-core

Applies to: `pg-index-health-core/src/main/java/io/github/mfvanek/pg/core/`

## ALL_EXTRACTORS_SHOULD_BE_FINAL

A `DbRowExtractor` implementation is `final`, with only `private` constructors and `final` fields; it reads values through `DbRow` by column name.

## CHECK_ON_HOST_CLASSES_SHOULD_RESIDE_IN_CORRECT_PACKAGE

Concrete subclasses of `AbstractCheckOnHost` reside in the `checks.host` package.
