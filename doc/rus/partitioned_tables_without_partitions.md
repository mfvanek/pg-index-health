# Проверка наличия секционированных таблиц без секций

Секционированная таблица сама по себе не хранит данные: каждая строка направляется в одну из её секций.
Если у секционированной таблицы нет ни одной секции, любая вставка в неё завершается ошибкой

```
ERROR: no partition of relation "orders" found for row
```

Обычно так бывает, когда миграция создаёт родительскую таблицу, а секции должен был создать внешний процесс
(pg_partman, cron-задача, код приложения), который не запустился или не был настроен в этом окружении.
Такую проблему легко пропустить: чтение из пустой секционированной таблицы работает и просто не возвращает строк,
поэтому ошибка проявляется только при первой записи.

При многоуровневом секционировании (sub-partitioning) промежуточная секция сама является секционированной таблицей.
Если у неё нет собственных секций, вставка падает только для той части диапазона ключа секционирования, которую покрывает эта секция
(например, только для определённого квартала), что делает проблему ещё менее заметной.

См. также https://www.postgresql.org/docs/current/ddl-partitioning.html

## SQL запрос

- [partitioned_tables_without_partitions.sql](https://github.com/mfvanek/pg-index-health-sql/blob/master/sql/partitioned_tables_without_partitions.sql)

## Тип проверки

- **runtime** (имеет смысл запускать на работающем инстансе БД: секции часто создаются динамически, поэтому проблема может проявиться спустя долгое время после выполнения миграций)
- **static** (может выполняться в компонентных\интеграционных тестах для проверки корректности миграций)

## Поддержка секционированных таблиц

Поддерживает секционированные таблицы.
Проверка выполняется для каждой секционированной таблицы, включая промежуточные уровни многоуровневой иерархии секций (подсекции).
Каждый уровень проверяется независимо: в результат попадает только самая глубокая пустая секционированная таблица,
её предки не попадают, так как у каждого из них есть потомок.
Секция может находиться в другой схеме, чем её родитель; каждая таблица попадает в результат в своей схеме.

## Скрипт для воспроизведения

```sql
create schema if not exists demo;

-- Секционированная таблица без секций: проверка найдёт её
create table if not exists demo."EmptyPartitioned"
(
    id bigint not null generated always as identity,
    created_at timestamptz not null default current_timestamp,
    primary key (id, created_at)
) partition by range (created_at);

-- ERROR: no partition of relation "EmptyPartitioned" found for row
insert into demo."EmptyPartitioned" default values;

-- Многоуровневая иерархия:
-- orders (p) -> orders_2026 (p) -> orders_2026_q1 (p) -> orders_2026_01 (r)
--                               -> orders_2026_q2 (p)  <- проверка найдёт эту таблицу
--            -> orders_2027 (p)                         <- проверка найдёт эту таблицу
create table if not exists demo.orders
(
    id bigint not null generated always as identity,
    created_at timestamptz not null,
    primary key (id, created_at)
) partition by range (created_at);

create table if not exists demo.orders_2026
    partition of demo.orders
    for values from ('2026-01-01') to ('2027-01-01')
    partition by range (created_at);

create table if not exists demo.orders_2026_q1
    partition of demo.orders_2026
    for values from ('2026-01-01') to ('2026-04-01')
    partition by range (created_at);

create table if not exists demo.orders_2026_01
    partition of demo.orders_2026_q1
    for values from ('2026-01-01') to ('2026-02-01');

create table if not exists demo.orders_2026_q2
    partition of demo.orders_2026
    for values from ('2026-04-01') to ('2026-07-01')
    partition by range (created_at);

create table if not exists demo.orders_2027
    partition of demo.orders
    for values from ('2027-01-01') to ('2028-01-01')
    partition by range (created_at);

-- Работает: строка попадает в orders_2026_01
insert into demo.orders (created_at) values ('2026-01-15');

-- ERROR: no partition of relation "orders_2026_q2" found for row
insert into demo.orders (created_at) values ('2026-05-15');
```

## Как исправить

Создайте недостающие секции:

```sql
create table if not exists demo."EmptyPartitioned_2026"
    partition of demo."EmptyPartitioned"
    for values from ('2026-01-01') to ('2027-01-01');

create table if not exists demo.orders_2026_04
    partition of demo.orders_2026_q2
    for values from ('2026-04-01') to ('2026-05-01');
```

или секцию по умолчанию, в которую попадут все строки, не подходящие ни под одну другую секцию:

```sql
create table if not exists demo."EmptyPartitioned_default"
    partition of demo."EmptyPartitioned" default;
```

Учтите, что секция по умолчанию лишь скрывает проблему отсутствующих секций.
Кроме того, при последующем создании новой секции PostgreSQL вынужден сканировать секцию по умолчанию,
чтобы убедиться, что в ней нет строк, относящихся к новой секции, и завершается ошибкой, если такие строки найдутся.

Если секции должны создаваться автоматически, проверьте процесс, который за это отвечает:

- [pg_partman](https://github.com/pgpartman/pg_partman): таблица должна быть зарегистрирована через `partman.create_parent()`,
  а `partman.run_maintenance()` (или фоновый процесс) должен быть запланирован и работать в этом окружении;
- cron-задачу или планировщик, который заранее создаёт секции;
- код приложения или миграции, которые должны создавать секции.

Если секционированная таблица больше не используется, удалите её.
