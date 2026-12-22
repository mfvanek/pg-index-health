# Nullability annotations

Applies to all Java code, including `src/test/java/` and `src/testFixtures/java/`.

## NO_REDUNDANT_NONNULL_IN_NULL_MARKED_PACKAGES

- Never write `@NonNull` in a `@NullMarked` package: everything there is non-null by default, including type arguments and bounds
  (`DatabaseCheckOnHost<Table>`, not `DatabaseCheckOnHost<@NonNull Table>`). Sonar reports it as `java:S6665`. Only `@Nullable` is written explicitly.
- A test class is in a `@NullMarked` package when production code or fixtures have a `package-info.java` with `@NullMarked` for the same package name.
- Packages without it (demo apps, `support` packages of tests) are not null-marked: `@NonNull` is meaningful there, do not remove it.
