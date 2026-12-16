## Breaking Changes — check beans of the Spring Boot starter are registered by a `BeanRegistrar`

### What changed

`DatabaseStructureChecksAutoConfiguration` no longer declares a `@Bean` method per check.
The beans of all standard checks are registered programmatically by a `BeanRegistrar` (Spring Framework 7).

The following stays the same:

- **bean names** — the uncapitalized simple class name of the check, e.g. `duplicatedIndexesCheckOnHost`;
- **bean types** — the concrete check class, e.g. `DuplicatedIndexesCheckOnHost`;
- **the set of beans** — one bean per standard check (see `Diagnostic`);
- **class-level conditions** — the checks are registered only when a `PgConnection` bean exists
  (since this release, `pg.index.health.test.enabled` must also be `true` or absent;
  see [starter-autoconfigure-module.md](starter-autoconfigure-module.md)).

The following has changed:

| Before                                                                                                       | After                                                                                                              |
|--------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------|
| A public `@Bean` method per check (e.g. `duplicatedIndexesCheckOnHost(PgConnection)`)                        | Removed                                                                                                            |
| `@ConditionalOnMissingBean` on each check bean: a user-declared bean of the same type replaced the starter's | Check beans are always registered                                                                                  |
| `@ConditionalOnClass(<check class>)` on each check bean                                                      | Removed: the check classes always come with the autoconfiguration (`pg-index-health-core` is its `api` dependency) |
| An entry per check in the condition evaluation report (`--debug`)                                            | Only the entry for `DatabaseStructureChecksAutoConfiguration` is present                                           |

If your application declares its own bean **with the type of a standard check**, it now clashes with the starter's bean:

- **with another bean name** — the context contains two beans of the same type:
  injecting the concrete check type fails with `NoUniqueBeanDefinitionException`,
  and a `List<DatabaseCheckOnHost<?>>` contains this check twice;
- **with the same bean name** — the application fails to start with `BeanDefinitionOverrideException`
  (Spring Boot forbids bean definition overriding by default). With `spring.main.allow-bean-definition-overriding=true`
  the starter's definition silently replaces yours.

Custom checks with their own types (see [custom checks](../../custom_checks.md)) are not affected.

### Migration

Remove your own beans of the standard check types. To skip a check, filter it out in the
[standard test](../../standard_test.md) instead of overriding its bean:

```java
// Before
@Bean
public DuplicatedIndexesCheckOnHost duplicatedIndexesCheckOnHost(final PgConnection pgConnection) {
    return new DuplicatedIndexesCheckOnHost(pgConnection);
}

// After: no bean declaration; skip the check in the test if needed
checks.stream()
    .filter(DatabaseCheckOnHost::isStatic)
    .filter(c -> !Diagnostic.DUPLICATED_INDEXES.getName().equals(c.getName()))
    .forEach(c ->
        assertThat(c.check(exclusions))
            .as(c.getName())
            .isEmpty());
```

## Breaking Changes — the `statisticsMaintenanceOnHost` bean has been removed

### What changed

The Spring Boot starter no longer creates the `statisticsMaintenanceOnHost` bean of type `StatisticsMaintenanceOnHost`
(the public method `DatabaseStructureChecksAutoConfiguration.statisticsMaintenanceOnHost(PgConnection)` has been removed).
The starter is intended for running static checks in tests, where resetting or reading the statistics of the database is of no use.

The `StatisticsMaintenanceOnHost` interface and its implementation `StatisticsMaintenanceOnHostImpl` in `pg-index-health-core` are unchanged.

### Migration

If you injected this bean, create the object yourself or declare the bean in your own configuration:

```java
// Before
@Autowired
private StatisticsMaintenanceOnHost statisticsMaintenanceOnHost;

// After
@Bean
public StatisticsMaintenanceOnHost statisticsMaintenanceOnHost(final PgConnection pgConnection) {
    return new StatisticsMaintenanceOnHostImpl(pgConnection);
}
```
