# pg-index-health-model

Applies to: `pg-index-health-model/src/main/java/io/github/mfvanek/pg/model/`

## ALL_PUBLIC_AND_NOT_ABSTRACT_CLASSES_SHOULD_BE_FINAL

Concrete public classes are `final`, with only `private` constructors (static factories `of()`, `ofNotNull()`, ...) and only `final` fields.

## ALL_CONCRETE_DB_OBJECTS_SHOULD_BE_COMPARABLE

A concrete `DbObject` implements `Comparable<T>`: `compareTo` starts with `Objects.requireNonNull(other, "other cannot be null")`,
compares by `tableName` first (where applicable; read `getTableName()` into local variables, it does a list access), then by the identifier.

## EQUALS_HASHCODE_COMPARETO_USE_ONLY_IDENTITY_FIELDS

`equals`, `hashCode` and `compareTo` use only the fields PostgreSQL identifies the object by, never attributes (e.g. `notNull`, `columnType`):
table — `tableName`; column — `tableName` + `columnName`; index/sequence — `tableName` + `indexName`/`sequenceName`;
constraint — `tableName` + `constraintName`; function — `functionName` + `functionSignature`; wrappers (`ForeignKey`, `IndexWithColumns`,
`TableWithColumns`, `ColumnWithSerialType`, ...) — the wrapped object only. `compareTo` is consistent with `equals`;
`EqualsVerifier` lists every non-identity field in `withIgnoredFields(...)`.

## AWARE_CLASSES_SHOULD_BE_INTERFACES

A type named `*Aware` is an interface; only abstract bases named `Abstract*` (e.g. `AbstractTableAware`) are exempt.

## PREDICATE_IMPLEMENTATIONS_SHOULD_RESIDE_IN_PREDICATES_PACKAGE

Every `Predicate` implementation, including abstract bases like `AbstractSkipTablesPredicate`, resides in the `predicates` package or below.

## COLUMNS_PARAMETERS_MUST_BE_LISTS

Column order matters (FK columns match referenced ones by position; `(a, b)` ≠ `(b, a)`): `ColumnsAware` factories take `List<Column>` or
`(Column, Column...)`, never `Collection`/`Iterable` (a `HashSet` gives a random order; `SequencedCollection` needs Java 21).
Keep the class Javadoc note explaining why columns are a `List`.
