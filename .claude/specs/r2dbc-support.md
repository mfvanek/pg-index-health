# Спецификация: независимость проверок от драйвера и поддержка R2DBC

Статус: спецификация согласована (2026-12-15). PR 1 смержен (#997), PR 2 смержен (#998), PR 3 смержен (#999). PR 4 в работе (ветка feature/starter-autoconfigure-module).
Журнал прогресса — в конце документа (раздел 11); обновлять после каждого PR.

## 1. Цель

1. Спрятать природу драйвера за абстракциями: проверки (`*CheckOnHost`, `*CheckOnCluster`), экстракторы,
   статистика и логгер не должны ничего знать о JDBC или R2DBC.
2. Добавить реализацию соединения поверх реактивного драйвера [r2dbc-postgresql](https://github.com/pgjdbc/r2dbc-postgresql).
3. Добавить Spring Boot стартер для реактивного стека (WebFlux + R2DBC), в котором нет JDBC и DBCP2.

Работа делится на два этапа: **этап 1 — рефакторинг** (только JDBC, без новой функциональности),
**этап 2 — реактивный стек**. Каждый PR оставляет сборку зелёной и может быть смержен отдельно.

## 2. Принятые решения

| № | Решение |
|---|---|
| D1 | API проверок остаётся **синхронным** (`List<T>`). R2DBC — транспорт; блокировка (`block`) спрятана внутри адаптера. |
| D2 | `ResultSetExtractor` удаляется **без deprecated-периода** (жёсткая замена). Вместо него `DbRowExtractor<T>` и `DbRow`. Метод `mapRow` удаляется; совместимость со Spring `JdbcClient`/`JdbcTemplate` сохраняется через публичный адаптер `JdbcDbRow.of(ResultSet)`: `(rs, rowNum) -> extractor.extractData(JdbcDbRow.of(rs))`. |
| D3 | Выполнение запроса уходит внутрь `PgConnection`. `PgConnection.getDataSource()` удаляется из общего интерфейса. |
| D4 | SQL хранится с **именованными параметрами** (`:schema_name_param`). Маркеры (`?` для JDBC, `$n` для R2DBC) подставляет адаптер драйвера. Параметры связываются **по имени**, а не по позиции. |
| D5 | Модуль соединения делится на API (`pg-index-health-connection`) и реализации (`pg-index-health-jdbc-connection`, `pg-index-health-r2dbc-connection`). |
| D6 | Стартеры: общий модуль `pg-index-health-test-autoconfigure` + `pg-index-health-test-starter` (JDBC) + новый `pg-index-health-r2dbc-test-starter`. Реактивное приложение не тянет JDBC и DBCP2. |
| D7 | Изоляция драйвера проверяется сборкой: ArchUnit-правило запрещает `java.sql`, `javax.sql`, `io.r2dbc`, `reactor` в `model`, `core`, `health`, `logger`, `generator`, а `module-info` этих модулей не содержит `requires java.sql`. |
| D8 | Паритет драйверов проверяется **тестом эквивалентности** (все стандартные проверки через JDBC и через R2DBC на одной БД дают одинаковый результат), а не дублированием ~110 тестовых классов. |

## 3. Не-цели

- **Неблокирующий API проверок** (`CompletionStage`/`Mono`/`Flux`). Обоснование:
  - статическим проверкам в тестах он ничего не даёт;
  - стриминг бессмысленен: результатов десятки строк, а `postProcessResults` и `acrossClusterResultsMapper` всё равно ждут весь список;
  - параллельный опрос хостов достижим и в синхронном API;
  - цена — второй вариант каждой точки API и «ненастоящая» асинхронность у JDBC.

  Единственное ограничение D1: runtime-проверки нельзя вызывать прямо на event-loop Reactor (`block()` бросит `IllegalStateException`).
  Документируем рецепт `Mono.fromCallable(() -> check.check(ctx)).subscribeOn(Schedulers.boundedElastic())`.
  Чтобы не закрывать путь, R2DBC-адаптер внутри строит `Mono<List<T>>`, а синхронный метод блокирует его на границе;
  async-метод можно будет позже добавить в `PgConnection` как `default` без breaking change.
- Перевод тестовой инфраструктуры (`DatabasePopulator`, `*Statement`, `ExecuteUtils`, `StatisticsAwareTestBase`) с JDBC — она остаётся на JDBC.
- Поддержка других реактивных драйверов (например, vertx-pg-client).

## 4. Текущее состояние: где JDBC протекает в API

| Место | Привязка |
|---|---|
| `connection.PgConnection#getDataSource()` | `javax.sql.DataSource` в публичном интерфейсе |
| `core.checks.common.ResultSetExtractor` + 19 классов в `core.checks.extractors` | `java.sql.ResultSet`; используются `getString`, `getLong`, `getDouble`, `getBoolean`, `getArray` |
| `core.checks.common.QueryExecutor`, `CheckInfo#getQueryExecutor()` | исполнитель запроса — часть `CheckInfo` |
| `core.utils.QueryExecutors` | `PreparedStatement`, позиционные `setString(1, …)`, `setDouble(2, …)` |
| `core.utils.NamedParametersParser`, `SqlQueryReader` | заменяют `:param` на `?` при загрузке SQL |
| `core.statistics.StatisticsQueryExecutor`, `StatisticsMaintenanceOnHostImpl` | JDBC-исполнитель; чтение по индексу колонки `rs.getObject(1, OffsetDateTime.class)` |
| `connection.PrimaryHostDeterminerImpl` | прямой JDBC-запрос `select not pg_is_in_recovery()` |
| `connection.exception.PgSqlException(SQLException)` | конструктор принимает только `SQLException` |
| `connection.factory.PgConnectionFactory#dataSourceFor`, `PgConnectionHelper` | DBCP2 |
| `connection.host.PgUrlParser`, `PgUrlValidators` | только `jdbc:postgresql://` и `jdbc:tc:postgresql:` |
| `module-info` модулей `core`, `health` | `requires java.sql` |
| стартер `DatabaseStructureHealthAutoConfiguration`, `DatabaseStructureHealthCondition` | `DataSource`, `spring.datasource.url` |
| `doc/custom_checks.md` | `NamedParametersParser.parse()`, `rowMapper::mapRow` с `JdbcClient` |

Хорошая новость: все `*CheckOnHost` только передают экстрактор в `super(...)`; запрос выполняет один `AbstractCheckOnHost`.
`AbstractCheckOnCluster`, `DatabaseManagementImpl`, `HighAvailabilityPgConnectionImpl`, `HighAvailabilityPgConnectionFactoryImpl` работают через `PgConnection`
и после PR 2 становятся независимыми от драйвера без изменений логики.

## 5. Целевая архитектура

### 5.1. Модули

```
pg-index-health-model
        ▲
pg-index-health-connection            (API: PgConnection, PgHost, HA, SqlQuery, DbRow, PgSqlException)
   ▲                ▲          ▲
   │   pg-index-health-jdbc-connection    pg-index-health-r2dbc-connection
   │   (JDBC + DBCP2)                     (r2dbc-postgresql + r2dbc-pool + reactor)
pg-index-health-core → pg-index-health → pg-index-health-logger
```

| Модуль (артефакт) | JPMS-имя | Пакеты | Зависимости (`api`/`implementation`) |
|---|---|---|---|
| `pg-index-health-connection` (новый) | `io.github.mfvanek.pg.connection` (имя переезжает из jdbc-модуля) | `connection`, `connection.host`, `connection.exception`, `connection.factory`, `connection.query` (новый) | `api(model)` |
| `pg-index-health-jdbc-connection` | `io.github.mfvanek.pg.connection.jdbc` | `connection.jdbc`, `connection.jdbc.factory` | `api(connection)`, `implementation(dbcp2)` |
| `pg-index-health-r2dbc-connection` (новый, этап 2) | `io.github.mfvanek.pg.connection.r2dbc` | `connection.r2dbc`, `connection.r2dbc.factory` | `api(connection)`, `api(r2dbc-spi)`, `implementation(r2dbc-postgresql, r2dbc-pool, reactor-core)` |
| `pg-index-health-core` | без изменений | без изменений | `api(connection)` вместо `api(jdbc-connection)` |
| `pg-index-health`, `pg-index-health-logger` | без изменений | без изменений | `api(connection)` вместо `api(jdbc-connection)` |
| `pg-index-health-testing` | без изменений | без изменений | остаётся на `jdbc-connection` (тестовая инфраструктура на JDBC) |
| `spring-boot-integration/pg-index-health-test-autoconfigure` (новый) | Automatic-Module-Name `io.github.mfvanek.pg.spring.autoconfigure` | `spring.autoconfigure` | `api(core)`, `implementation(spring-boot-autoconfigure)` |
| `spring-boot-integration/pg-index-health-test-starter` | `io.github.mfvanek.pg.spring` | `spring` (без изменений) | `api(test-autoconfigure)`, `api(jdbc-connection)` |
| `spring-boot-integration/pg-index-health-r2dbc-test-starter` (новый, этап 2) | `io.github.mfvanek.pg.spring.r2dbc` | `spring.r2dbc` | `api(test-autoconfigure)`, `api(r2dbc-connection)` |

Важно для JPMS: пакеты не должны делиться между модулями (split packages).
Поэтому JDBC-реализация уезжает в собственные пакеты `connection.jdbc*`, а всё нейтральное остаётся в прежних пакетах `connection*`
(для пользователей нейтральных типов импорты не меняются).

Распределение существующих классов при разделении (PR 3):

| Класс | Куда |
|---|---|
| `PgConnection`, `HighAvailabilityPgConnection`, `HighAvailabilityPgConnectionImpl`, `PrimaryHostDeterminer`, `PrimaryHostDeterminerImpl` | API, `connection` |
| `HostAware`, `PgHost`, `PgHostImpl`, `PgUrlParser`, `PgUrlValidators` | API, `connection.host` |
| `PgSqlException` | API, `connection.exception` |
| `ConnectionCredentials`, `HighAvailabilityPgConnectionFactory`, `HighAvailabilityPgConnectionFactoryImpl`, `PgConnectionFactory` (без `dataSourceFor`), `PgConnectionValidators` | API, `connection.factory` |
| `SqlQuery`, `DbRow`, `DbRowExtractor`, `BindMarkers`, `NamedParametersParser` | API, `connection.query` |
| `PgConnectionImpl` → **`JdbcPgConnection`**, `JdbcDbRow` | JDBC, `connection.jdbc` |
| `PgConnectionFactoryImpl` → **`JdbcPgConnectionFactory`** (+ `dataSourceFor`), `PgConnectionHelper` | JDBC, `connection.jdbc.factory` |

`PgConnectionValidators` сейчас package-private и используется `PgConnectionHelper`; решено в PR 3: `PgConnectionHelper` проверяет логин и пароль через `Validators.notBlank` из model,
`PgConnectionValidators` остаётся package-private в API-модуле.

### 5.2. Ключевые API

#### `DbRow` (`connection.query`)

Текущая строка результата. Валидна только внутри вызова `DbRowExtractor#extractData` (у R2DBC `Row` живёт только в колбэке `map`),
поэтому `PgConnection` не возвращает строки наружу, а принимает экстрактор.

```java
public interface DbRow {
    String getString(String columnName);              // SQL NULL -> исключение с именем колонки
    @Nullable String getNullableString(String columnName);
    long getLong(String columnName);                  // SQL NULL -> 0 (как JDBC)
    double getDouble(String columnName);              // SQL NULL -> 0.0 (как JDBC); numeric/real/int -> через Number
    boolean getBoolean(String columnName);            // SQL NULL -> false (как JDBC)
    String[] getStringArray(String columnName);       // text[]; SQL NULL -> исключение с именем колонки
    <T> @Nullable T getObject(String columnName, Class<T> type); // например, OffsetDateTime
}
```

- Доступ только **по имени колонки**. Запросы, читающие по индексу, получают алиасы
  (`select stats_reset ...`, `select not pg_is_in_recovery() as is_primary`, `select pg_stat_reset() as reset`).
- Семантика `NULL` для примитивов совпадает с JDBC, чтобы ни один экстрактор не изменил поведение.
- `getString` не-`@Nullable`, чтобы экстракторы прошли NullAway без изменений логики. В PR 1 проверить SQL всех проверок:
  если какая-то строковая колонка может быть `NULL`, экстрактор использует `getNullableString`.

#### `DbRowExtractor<T>` (`connection.query`)

```java
@FunctionalInterface
public interface DbRowExtractor<T> {
    T extractData(DbRow row);
}
```

Без checked-исключений. Адаптеры оборачивают ошибки драйвера в `PgSqlException`.
ArchUnit-правило `ALL_EXTRACTORS_SHOULD_BE_FINAL` переносится на `DbRowExtractor` (обновить `ArchitectureTest` и `.claude/rules/pg-index-health-core.md`).

#### `SqlQuery` (`connection.query`)

Иммутабельный разобранный запрос. Разбор именованных параметров выполняется **один раз** (логика текущего `NamedParametersParser`:
пропуск строковых литералов, quoted identifiers, комментариев, dollar-quoting и `::`).

```java
public final class SqlQuery {
    public static SqlQuery of(String sqlWithNamedParameters);
    public String getOriginalSql();
    public List<String> getParameterNames();          // уникальные имена в порядке первого появления
    public String render(BindMarkers markers);        // JDBC: "?" на каждое вхождение; R2DBC: "$k" по индексу имени
    public List<String> getParameterOccurrences();    // имена в порядке вхождений (для JDBC-биндинга)
}
```

`BindMarkers` — маленький enum/стратегия (`QUESTION_MARK`, `DOLLAR_INDEXED`) в том же пакете.
Рендеринг кэшируется (не пересчитывать на каждый вызов).

Связывание параметров: `Map<String, Object>`; допустимые типы значений — `String`, `Long`, `Integer`, `Double`, `Boolean`.
Если запрос использует параметр, которого нет в карте, — `IllegalArgumentException` **до** обращения к БД.
Лишние значения в карте игнорируются (контекст всегда передаёт все известные параметры).

Голый `?` вне литералов/комментариев: открытый вопрос Q1 (раздел 10).

#### `PgConnection` (`connection`)

```java
public interface PgConnection extends HostAware {
    <T> List<T> executeQuery(SqlQuery query, Map<String, ?> parameters, DbRowExtractor<T> extractor);

    default <T> List<T> executeQuery(SqlQuery query, DbRowExtractor<T> extractor) {
        return executeQuery(query, Map.of(), extractor);
    }
}
```

- `JdbcPgConnection`: `connection.prepareStatement(query.render(QUESTION_MARK))`, биндинг по `getParameterOccurrences()`,
  итерация `ResultSet` с `JdbcDbRow`. Логика переносится из `QueryExecutors` (включая логирование `FINE`).
- `R2dbcPgConnection` (этап 2): `Flux.usingWhen(connectionFactory.create(), c -> execute, Connection::close)`, маркеры `$k`,
  `bind(index, value)`, `result.map((row, meta) -> extractor.extractData(new R2dbcDbRow(row)))`, `collectList().block(timeout)`.
- `equals`/`hashCode` по `PgHost`, как сейчас у `PgConnectionImpl`.

#### `PgSqlException` (`connection.exception`)

```java
public class PgSqlException extends RuntimeException {
    public PgSqlException(@Nullable String message, @Nullable String sqlState, Throwable cause);
    public @Nullable String getSqlState();
}
```

Конструктор от `SQLException` удаляется (API-модуль не зависит от `java.sql`). JDBC-адаптер передаёт `SQLException#getSQLState()`,
R2DBC — `R2dbcException#getSqlState()`.

#### Проверки (`core`)

- `CheckInfo#getQueryExecutor()` и `QueryExecutor` удаляются. `CheckInfo#getSqlQuery()` возвращает `SqlQuery`.
- Параметры строятся из `PgContext` одной функцией (например, `core.utils.QueryParameters.of(PgContext)`):
  `schema_name_param` → `getSchemaName()`, `bloat_percentage_threshold` → `getBloatPercentageThreshold()`,
  `remaining_percentage_threshold` → `getRemainingPercentageThreshold()`.
  Позиционная связка «схема = 1, порог = 2» исчезает; фабрики `ofBloat`/`ofRemainingPercentage` остаются только ради признаков runtime/topology
  (если после рефакторинга они совпадут с `ofRuntime`, их можно слить — решить в PR 2, `Diagnostic` от этого не меняется).
- `AbstractCheckOnHost`: поле `rowMapper` типа `DbRowExtractor<T>`; `executeQuery(ctx, extractor)` вызывает
  `pgConnection.executeQuery(checkInfo.getSqlQuery(), QueryParameters.of(ctx), extractor)`.
- `StandardCheckInfo.ofStatic(String checkName, String sqlQuery)` принимает SQL **с именованными параметрами** и сам строит `SqlQuery`.
- `SqlQueryReader` возвращает исходный текст; `NamedParametersParser` становится внутренней деталью `SqlQuery` (удаляется из публичного API `core.utils`).
- `QueryExecutors`, `StatisticsQueryExecutor` удаляются. `StatisticsMaintenanceOnHostImpl` и `PrimaryHostDeterminerImpl` вызывают `pgConnection.executeQuery`.

### 5.3. Контракты поведения адаптеров

| Аспект | JDBC | R2DBC |
|---|---|---|
| Маркеры параметров | `?` на каждое вхождение | `$k` по индексу уникального имени |
| `getLong`/`getDouble` | `ResultSet#getLong/getDouble` | `row.get(name, Number.class)` → `longValue()/doubleValue()`; `null` → 0 |
| `getBoolean` | `ResultSet#getBoolean` | `row.get(name, Boolean.class)`; `null` → `false` |
| `getStringArray` | `(String[]) rs.getArray(name).getArray()` | `row.get(name, String[].class)` |
| `getObject(name, OffsetDateTime.class)` | `rs.getObject(name, type)` | `row.get(name, type)` |
| Ошибки | `SQLException` → `PgSqlException` | `R2dbcException` → `PgSqlException`; прочие исключения экстрактора пробрасываются как есть |
| Ресурсы | try-with-resources: `Connection`, `PreparedStatement`, `ResultSet` | `usingWhen` закрывает соединение и при ошибке, и при отмене |
| Таймаут | нет (как сейчас) | `block(Duration)`; значение по умолчанию задаётся фабрикой, настраивается |

Если хотя бы одна строка выдаёт разные значения у двух адаптеров — это баг адаптера; ловится тестом эквивалентности (раздел 6).

### 5.4. URL и `PgHost` для R2DBC

- `PgHostImpl` равен по `hostName + port`, поэтому хосты JDBC и R2DBC для одного сервера равны — это желательно.
- `PgUrlParser`/`PgUrlValidators` обобщаются на набор поддерживаемых префиксов:
  `jdbc:postgresql://`, `jdbc:tc:postgresql:`, `r2dbc:postgresql://`, `r2dbc:pool:postgresql://`, `r2dbc:tc:postgresql:`.
  Это строковые константы, зависимости от R2DBC в API-модуле не появляется. `PgHost#getPgUrl()` хранит исходный URL.
- Многохостовые URL R2DBC (`r2dbc:postgresql:failover://h1,h2/db?targetServerType=...` и т. п.): поддерживаем те формы, которые нужны
  `HighAvailabilityPgConnectionFactoryImpl` для разбиения на URL отдельных хостов. Точный перечень — открытый вопрос Q2.

## 6. Стратегия тестирования

- 100% JaCoCo во всех новых и изменённых модулях; плагин pitest — в `pg-index-health-connection` и `pg-index-health-r2dbc-connection`
  (как сейчас в `pg-index-health-jdbc-connection`) и в `pg-index-health-test-autoconfigure`, `pg-index-health-r2dbc-test-starter`.
- Модульные тесты адаптеров `JdbcDbRow` и `R2dbcDbRow` на все методы, включая `NULL` и все числовые типы PostgreSQL
  (`int2/int4/int8/numeric/real/double precision`).
- Тесты `SqlQuery`: перенос существующих тестов `NamedParametersParser` + рендеринг обоих стилей маркеров + повторяющееся имя параметра + отсутствующий параметр.
- Существующие ~110 тестов проверок работают через JDBC и меняются только механически (импорты, тип экстрактора).
- **Тест эквивалентности** (этап 2, модуль `pg-index-health-r2dbc-connection`, `testImplementation(core)` + `testFixtures(core)`):
  - один тест на статические проверки: фикстура, объединяющая методы `DatabasePopulator`, на которых проверки дают непустые результаты;
    для каждой проверки из `StandardChecksOnHost` результат через R2DBC совпадает с результатом через JDBC
    (`usingRecursiveFieldByFieldElementComparator`, порядок важен), и не меньше N проверок вернули непустой результат (защита от пустого равенства);
  - второй тест — на runtime-проверки поверх `StatisticsAwareTestBase`;
  - соблюдаем правило «один `executeTestOnDatabase` на тест, без циклов в тесте» — сравнение по всем проверкам выносится в вспомогательный метод assert.
- HA для R2DBC: тест `HighAvailabilityPgConnectionFactoryImpl` + `R2dbcPgConnectionFactory` на `PostgreSqlClusterWrapper`.
- Стартеры: перенос существующих тестов автоконфигурации в соответствующие модули; для R2DBC — тесты условий (URL, отсутствие бина `ConnectionFactory`,
  `pg.index.health.test.enabled=false`) и сравнение числа бинов проверок с `Diagnostic.values()`.
- ArchUnit (D7): правило в `ArchitectureTest` модулей `model`, `core`, `health`; для `logger`/`generator` — добавить тест, если там нет `ArchitectureTest`.

## 7. Документация и миграция

- Миграционный документ для breaking changes этапа 1: `doc/migration/v.<текущая версия>/`.
  Версию читать из `build.gradle.kts` (`allprojects { version = ... }`) в момент PR; на 2026-12-15 это `0.61.0`.
  Описать: удаление `ResultSetExtractor`/`mapRow`, `QueryExecutor`, `QueryExecutors`, `NamedParametersParser`, `PgConnection#getDataSource()`;
  переименования `PgConnectionImpl` → `JdbcPgConnection`, `PgConnectionFactoryImpl` → `JdbcPgConnectionFactory` и смену их пакетов;
  новый артефакт `pg-index-health-connection`; новую сигнатуру `PgSqlException`; `ofStatic` принимает SQL с именованными параметрами;
  перенос `DatabaseStructureChecksAutoConfiguration` в `pg-index-health-test-autoconfigure`.
- `doc/custom_checks.md`: пример без `NamedParametersParser.parse()`; раздел про `JdbcClient` **сохраняется** (требование: проверки должны работать с `JdbcClient`) и использует `JdbcDbRow.of(rs)`;
  дополнительно показать вариант `doCheck` через `pgConnection.executeQuery(...)` (именованные параметры теперь поддерживаются из коробки).
- Новые публичные классы — Javadoc с `@since <текущая версия>` (правило `.claude/rules/javadoc.md`).
- Этап 2: README (раздел про R2DBC и реактивный стартер), документ для R2DBC-стартера с рецептом `boundedElastic`,
  `pg-index-health-bom` — новые артефакты.
- Обновить `CLAUDE.md` (таблица модулей, шаги «Implementing a new check» про экстракторы) и `.claude/rules/*` с путями/именами классов.

## 8. Этап 1 — рефакторинг (только JDBC)

Общий критерий приёмки каждого PR этапа 1: `./gradlew build` зелёный, внешнее поведение проверок не меняется
(те же результаты на тех же фикстурах), новых зависимостей нет.

### PR 1. `DbRow` и `DbRowExtractor` вместо `ResultSetExtractor`

Объём:
- Добавить `DbRow`, `DbRowExtractor` в пакет `io.github.mfvanek.pg.connection.query` текущего модуля `pg-index-health-jdbc-connection`
  (пакет финальный; в PR 3 переезжает вместе с API-модулем без смены пакета), экспортировать в `module-info`, `package-info` с `@NullMarked`.
- Публичный JDBC-адаптер `JdbcDbRow` (`of(ResultSet)`) сразу в итоговом пакете `io.github.mfvanek.pg.connection.jdbc` jdbc-модуля; нужен и `QueryExecutors`, и пользователям `JdbcClient`.
- Перевести 19 экстракторов, `AbstractCheckOnHost`, `ColumnsWithInconsistentTypesCheckOnHost`, `StatisticsMaintenanceOnHostImpl`
  (запрос со `stats_reset` — по имени колонки), `QueryExecutors`, `StatisticsQueryExecutor`, `QueryExecutor` на `DbRowExtractor`.
- Удалить `ResultSetExtractor` (вместе с `mapRow`).
- Тесты экстракторов: мокать `DbRow` вместо `ResultSet` (проще, без `SQLException`).
- ArchUnit-правило экстракторов → `DbRowExtractor`; обновить `.claude/rules/pg-index-health-core.md`, `CLAUDE.md`.
- Миграционный документ (раздел про экстракторы), `doc/custom_checks.md` (`JdbcClient`: `rowMapper::mapRow` → `JdbcDbRow.of(rs)`), демо `postgres-demo-app` (`AllPrimaryKeysMustBeNamedAsIdCheckOnHost`).

Вне объёма: изменение сигнатуры `PgConnection`, разбор параметров.

### PR 2. `SqlQuery` и выполнение запросов внутри `PgConnection`

Объём:
- `SqlQuery`, `BindMarkers` в `connection.query`; логика и тесты `NamedParametersParser` переезжают туда.
- `PgConnection#executeQuery(SqlQuery, Map, DbRowExtractor)`; реализация в `PgConnectionImpl` (использует `JdbcDbRow`).
- Удалить `getDataSource()` из `PgConnection` и из `PgConnectionImpl` (решение: фабрики возвращают `PgConnection`, доступа к `DataSource` через соединение нет).
- `PgSqlException(String, String, Throwable)` перенесён в PR 3 (нужен только при выносе в API-модуль).
- Фабрики `ofBloat`/`ofRemainingPercentage` удалены, `Diagnostic` использует `ofRuntime` (Q4).
- `PrimaryHostDeterminerImpl`, `StatisticsMaintenanceOnHostImpl` через `pgConnection.executeQuery`.
- `core`: удалить `QueryExecutor`, `QueryExecutors`, `StatisticsQueryExecutor`, `NamedParametersParser`; `CheckInfo#getSqlQuery()` → `SqlQuery`;
  `QueryParameters.of(PgContext)`; `StandardCheckInfo.ofStatic(name, sqlWithNamedParams)`; `SqlQueryReader` без подстановки `?`.
- Убрать `requires java.sql` из `module-info` модулей `core` и `health` (если что-то ещё требует — это недоделка PR).
- Тесты, которым нужен `DataSource`, берут его из `DatabaseAwareTestBase.getDataSource()` (уже так), а не из `PgConnection`.
- Миграционный документ, `doc/custom_checks.md`.

Риск: тесты, мокающие `QueryExecutor`/`StatisticsQueryExecutor` (например, для `StatisticsMaintenanceOnHostImpl`), переписать на мок `PgConnection`.

### PR 3. Разделение модуля соединения

Объём:
- Новый модуль `pg-index-health-connection` (JPMS `io.github.mfvanek.pg.connection`) — нейтральные классы по таблице из 5.1.
- `PgSqlException(@Nullable String message, @Nullable String sqlState, Throwable cause)` + `getSqlState()`; удалить конструктор от `SQLException` (перенесено из PR 2).
- `pg-index-health-jdbc-connection` → JPMS `io.github.mfvanek.pg.connection.jdbc`, пакеты `connection.jdbc*`;
  `PgConnectionImpl` → `JdbcPgConnection`, `PgConnectionFactoryImpl` → `JdbcPgConnectionFactory`; `dataSourceFor` — только у JDBC-фабрики.
- Зависимости: `core`, `health`, `logger` — `api(connection)`; `testing`, стартер — `api(jdbc-connection)`;
  testFixtures `pg-index-health-jdbc-connection` разнести по смыслу (что нейтрально — в API-модуль).
- `pg-index-health-bom`, публикация нового артефакта, агрегация JaCoCo, pitest-плагин на новом модуле.
- ArchUnit-правило D7 (в `model`, `core`, `health`; при необходимости новые `ArchitectureTest`).
- `CLAUDE.md` (таблица модулей), миграционный документ (артефакты, пакеты, переименования).

Критерий: `core`, `health`, `logger` компилируются без `pg-index-health-jdbc-connection` в compile classpath.

### PR 4. Общий модуль автоконфигурации стартеров

Объём:
- Новый модуль `spring-boot-integration/pg-index-health-test-autoconfigure`: `DatabaseStructureChecksAutoConfiguration`
  (с `StandardChecksRegistrar`, `CHECK_TYPES`) в пакете `io.github.mfvanek.pg.spring.autoconfigure`;
  `@AutoConfiguration(afterName = <JDBC auto-config FQN>)` (R2DBC-имя добавляется в PR 6), `@ConditionalOnBean(PgConnection.class)`,
  `@ConditionalOnProperty(pg.index.health.test.enabled)`; свой `AutoConfiguration.imports`; зависимость `spring-boot-autoconfigure` (не стартер).
- `pg-index-health-test-starter` оставляет `DatabaseStructureHealthAutoConfiguration`, `DatabaseStructureHealthCondition`,
  `DatabaseStructureHealthProperties` в пакете `io.github.mfvanek.pg.spring` (для пользователей JDBC-стартера не меняется), зависит от autoconfigure-модуля.
- Тесты стартера остаются интеграционными (обе конфигурации) + тест, что `afterName` checks-конфигурации содержит JDBC-автоконфигурацию;
  в новом модуле — свои тесты на моке `PgConnection` (`beansCompleteness`) и `ArchitectureTest` (D7 + правила `@Bean` с `allowEmptyShould`);
  обновить `.claude/rules/spring-boot-integration.md`, `CLAUDE.md` (шаг 6 «Register»).
- Демо-приложения не меняются (зависят от стартера).

Альтернатива для обсуждения на ревью: объединить PR 3 и PR 4, если PR 3 получится небольшим.

## 9. Этап 2 — реактивный стек

### PR 5. Модуль `pg-index-health-r2dbc-connection`

Объём:
- `R2dbcPgConnection` (`ConnectionFactory` + `PgHost`, фабрики `of(ConnectionFactory, PgHost)`, `ofUrl(ConnectionFactory, String r2dbcUrl)`),
  `R2dbcDbRow`, маппинг ошибок, таймаут `block`.
- `R2dbcPgConnectionFactory implements PgConnectionFactory` (r2dbc-pool), совместимая с `HighAvailabilityPgConnectionFactoryImpl`.
- Обобщение `PgUrlParser`/`PgUrlValidators` на префиксы R2DBC (раздел 5.4) в API-модуле.
- Зависимости в `gradle/libs.versions.toml`: `org.postgresql:r2dbc-postgresql`, `io.r2dbc:r2dbc-pool`, `io.r2dbc:r2dbc-spi`, `reactor-core` (BOM).
  Проверить JPMS-имена (`r2dbc.spi`, `r2dbc.postgresql`, `r2dbc.pool`, `reactor.core`) и совместимость с Java 17.
- `pg-index-health-testing`: метод получения R2DBC-URL у `PostgreSqlContainerWrapper`/`PostgreSqlClusterWrapper` (строка, без зависимости от R2DBC).
- Тест эквивалентности (раздел 6), тесты HA, тесты адаптера.
- `pg-index-health-bom`, публикация, JaCoCo, pitest; README (кратко).

### PR 6. `pg-index-health-r2dbc-test-starter` и демо-приложение

Объём:
- Модуль `spring-boot-integration/pg-index-health-r2dbc-test-starter`, пакет `io.github.mfvanek.pg.spring.r2dbc`:
  - `DatabaseStructureHealthR2dbcAutoConfiguration`: `@AutoConfiguration(afterName = R2DBC auto-config Spring Boot 4)`,
    `@ConditionalOnClass(ConnectionFactory, PostgresqlConnectionFactory)`, `@ConditionalOnProperty(pg.index.health.test.enabled)`,
    бин `PgConnection` с `@ConditionalOnBean(ConnectionFactory)` + `@ConditionalOnMissingBean`;
  - условие по URL: свойство `spring.r2dbc.url` (имя настраивается) начинается с поддерживаемого R2DBC-префикса; если свойства нет — match (как в JDBC-стартере);
  - свойства `pg.index.health.test.*`: `connection-factory-bean-name` (по умолчанию `connectionFactory`), `r2dbc-url-property-name` (по умолчанию `spring.r2dbc.url`);
  - определение `PgHost`, когда URL нет (например, `@ServiceConnection`): из бина `R2dbcConnectionDetails` (`ConnectionFactoryOptions` HOST/PORT/DATABASE) — проверить API Spring Boot 4 (Q3).
- **Обязательно:** добавить FQN `DatabaseStructureHealthR2dbcAutoConfiguration` в `afterName` `DatabaseStructureChecksAutoConfiguration`
  (алфавитная предсортировка ставит `...spring.autoconfigure` раньше `...spring.r2dbc`, без `afterName` бинов проверок не будет)
  и тест в R2DBC-стартере, что `afterName` его содержит (как в JDBC-стартере).
- Метаданные свойства `pg.index.health.test.enabled` (и остальных `pg.index.health.test.*`) для R2DBC-стартера: сейчас их объявляет только
  `DatabaseStructureHealthProperties` JDBC-стартера (configuration-processor).
- Демо-приложение `spring-boot-integration/r2dbc-demo-app` (WebFlux + R2DBC + Testcontainers, без JDBC в classpath);
  схема — через инициализацию R2DBC Spring Boot (`schema.sql`); стандартный тест из `doc/standard_test.md`.
- Тест, что в classpath R2DBC-стартера нет `pg-index-health-jdbc-connection`, DBCP2 и `org.postgresql:postgresql`.
- Документация: README, `doc/` для реактивного стартера с рецептом `boundedElastic`, `doc/standard_test.md` (вариант для R2DBC), BOM.

## 10. Открытые вопросы

| № | Вопрос | Когда решить |
|---|---|---|
| Q1 | Отвергать ли в `SqlQuery` голый `?` вне литералов (подсказка мигрирующим пользователям, которые передают уже разобранный SQL) — ценой запрета jsonb-операторов `?`, `?\|`, `?&` в пользовательских запросах. Решено в PR 2: **не отвергать** — удалённый `NamedParametersParser` и так даёт ошибку компиляции, а jsonb-операторы продолжают работать. | PR 2 |
| Q2 | Какие многохостовые формы URL r2dbc-postgresql поддерживать в `PgUrlParser`. | PR 5 |
| Q3 | Как получить хост/порт в R2DBC-стартере без URL: `R2dbcConnectionDetails` в Spring Boot 4 (имя класса и пакет), fallback-запрос к БД или ошибка с подсказкой. | PR 6 |
| Q4 | Сливать ли `ofBloat`/`ofRemainingPercentage` с `ofRuntime` после перехода на именованные параметры. Решено в PR 2: **слить**. | PR 2 |
| Q5 | Объединять ли PR 3 и PR 4. Решено: **не объединять**. | после PR 3 |

## 11. Журнал прогресса

| PR | Статус | Ветка / коммит | Заметки |
|---|---|---|---|
| PR 1 | смержен | #997 (b5eec2fd) | `JdbcDbRow` сразу публичный в `connection.jdbc` (jdbc-модуль), а не временный в `core.utils`: нужен для `JdbcClient` (`(rs, n) -> extractor.extractData(JdbcDbRow.of(rs))`); `getNullableString` не добавлен — не понадобился |
| PR 2 | смержен | #998 (9eea79f9) | `SqlQuery` получил `equals`/`hashCode`/`toString` по тексту; разбор возвращает `ParsedQuery` (record); FINE-логирование переехало в `PgConnectionImpl`; HA-тест мокает `PgConnection.executeQuery`; исключение SpotBugs `SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING` для `PgConnectionImpl`; демо-приложения включают trace-лог для `PgConnectionImpl` вместо `QueryExecutors` |
| PR 3 | смержен | #999 (1ef75141) | `PgSqlException(@Nullable message, @Nullable sqlState, cause)`, JDBC-обёртка — package-private `JdbcExceptions.wrap`; `PgConnectionHelper` проверяет логин/пароль через `Validators.notBlank` (`PgConnectionValidators` остаётся package-private в API); testFixtures: `LogsCaptor` → API-модуль (пакет прежний), `PostgresVersionReader` → jdbc-модуль, пакет `connection.jdbc.fixtures.support`; ArchUnit D7 в `model`, `connection`, `core`, `health`, `logger`, `generator` (`DoNotIncludeTests`); `testing` остаётся на `api(jdbc-connection)`; тесты API-модуля без БД (моки `PgConnection`, хелпер `PgConnectionMocks`), сценарии с БД — `*WithJdbcTest` в jdbc-модуле, петли connection(test) → testing → jdbc нет |
| PR 4 | реализован, не закоммичен | feature/starter-autoconfigure-module | свой `AutoConfiguration.imports` в autoconfigure-модуле; в `afterName` пока только JDBC-автоконфигурация (R2DBC добавить в PR 6); новый `@ConditionalOnProperty(pg.index.health.test.enabled)` на checks-конфигурации; тесты стартера остаются интеграционными, в новом модуле — свои тесты на моке `PgConnection` (`beansCompleteness` переехал туда) и `ArchitectureTest` (D7 + запрет `connection.jdbc..`); README упоминает `pg-index-health-jdbc-connection`; код-ревью отдельным агентом: все 6 замечаний исправлены (тест `afterName` в стартере, правила `@Bean` в `ArchitectureTest` нового модуля, `spring-boot-autoconfigure` вместо стартера, миграционные документы, спека PR 6) |
| PR 5 | не начат | | |
| PR 6 | не начат | | |
