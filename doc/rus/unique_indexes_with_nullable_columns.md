# Проверка наличия уникальных индексов с nullable колонками, которые не предотвращают дубликаты

Уникальный индекс (или ограничение уникальности, которое всегда реализуется уникальным индексом) гарантирует уникальность
только для строк, в которых все ключевые колонки не равны `null`.
В PostgreSQL `null` не равен другому `null`, поэтому по умолчанию строки со значением `null` в любой из ключевых колонок
считаются различными, и их можно добавить сколько угодно.

Типичный пример — мягкое удаление (soft delete):

```sql
alter table demo.users add constraint users_email_deleted_at_key unique (email, deleted_at);
```

Автор ожидает, что для каждого email будет только один активный пользователь.
Но у всех активных пользователей `deleted_at = null`, поэтому ограничение позволяет добавить двух активных пользователей с одинаковым email.
Ограничение ничего не защищает именно там, где защита нужна.

То же самое относится к уникальному индексу по одной nullable колонке: он допускает любое количество строк со значением `null`.
Иногда это сделано намеренно (необязательное значение, которое должно быть уникальным, если задано), но в этом случае
лучше явно выразить намерение с помощью частичного индекса (см. [Как исправить](#как-исправить)).

Подробности в [официальной документации](https://www.postgresql.org/docs/current/indexes-unique.html)
и в [разделе об ограничениях уникальности](https://www.postgresql.org/docs/current/ddl-constraints.html#DDL-CONSTRAINTS-UNIQUE-CONSTRAINTS).

## Какие индексы проверяются

Проверка находит уникальные индексы и ограничения уникальности, у которых хотя бы одна ключевая колонка допускает `null`.

- Первичные ключи игнорируются: их колонки всегда `not null`.
- Индексы, объявленные с `nulls not distinct` (PostgreSQL 15+), игнорируются.
- Учитываются только ключевые колонки. Колонки из секции `include` не участвуют в обеспечении уникальности и игнорируются.
- Выражения (например, `lower(email)`) не проверяются.
- В частичном индексе nullable колонка, упомянутая в условии (предикате), игнорируется,
  так как такое условие обычно исключает значения `null` (например, `where external_id is not null`).

Для найденного индекса возвращаются все его ключевые колонки в исходном порядке вместе с признаком допустимости `null`,
поэтому видно, какие из них допускают `null`.

## SQL запрос

- [unique_indexes_with_nullable_columns.sql](https://github.com/mfvanek/pg-index-health-sql/blob/master/sql/unique_indexes_with_nullable_columns.sql)

## Тип проверки

- **static** (может выполняться на пустой БД в компонентных\интеграционных тестах)

## Поддержка секционированных таблиц

Поддерживает секционированные таблицы.
Проверка выполняется на самой секционированной таблице (родительской). Индексы на отдельных секциях (потомках) игнорируются.

## Скрипт для воспроизведения

```sql
create schema if not exists demo;

create table if not exists demo.users
(
    id bigint not null generated always as identity primary key,
    email text not null,
    external_id text, -- nullable
    deleted_at timestamptz, -- nullable
    constraint users_email_deleted_at_key unique (email, deleted_at) -- проверка найдёт это ограничение
);

-- проверка найдёт этот индекс: допускается любое количество строк с external_id = null
create unique index if not exists users_external_id_idx on demo.users (external_id);

-- Обе строки будут добавлены: null не равен null, поэтому ограничение не видит дубликата
insert into demo.users (email) values ('john@example.com');
insert into demo.users (email) values ('john@example.com');

-- Возвращает 2 активных пользователя с одинаковым email
select * from demo.users where email = 'john@example.com' and deleted_at is null;

-- Для секционированных таблиц.
-- Проверка найдёт только индекс на родительской таблице; индексы на секциях игнорируются.
create table if not exists demo.orders_partitioned
(
    id bigint not null generated always as identity,
    order_number text, -- nullable
    created_at timestamptz not null default current_timestamp,
    primary key (id, created_at),
    constraint orders_partitioned_order_number_created_at_key unique (order_number, created_at) -- проверка найдёт это ограничение
) partition by range (created_at);

create table if not exists demo.orders_partitioned_default
    partition of demo.orders_partitioned default;
```

## Как исправить

Выберите один из вариантов в зависимости от смысла nullable колонки.

Если колонка всегда должна иметь значение, объявите её как `not null`:

```sql
update demo.orders_partitioned set order_number = 'unknown-' || id where order_number is null;

alter table demo.orders_partitioned alter column order_number set not null;
```

Учтите, что `set not null` сканирует всю таблицу под блокировкой `ACCESS EXCLUSIVE`.
Для больших таблиц сначала добавьте ограничение `check` с опцией `not valid` и провалидируйте его отдельно
(подробнее см. [columns_with_nullable_boolean](columns_with_nullable_boolean.md#как-исправить)).

Если значения `null` должны считаться равными, объявите индекс с `nulls not distinct` (PostgreSQL 15+):

```sql
alter table demo.users drop constraint users_email_deleted_at_key;

alter table demo.users
    add constraint users_email_deleted_at_key unique nulls not distinct (email, deleted_at);
```

Если уникальность нужна только для части строк, используйте частичный уникальный индекс.
Для мягкого удаления это обычно означает «email уникален среди активных пользователей»:

```sql
alter table demo.users drop constraint users_email_deleted_at_key;

create unique index if not exists users_email_active_idx on demo.users (email) where deleted_at is null;
```

Для необязательного значения, которое должно быть уникальным, если задано, явно исключите значения `null`.
Такой индекс делает намерение очевидным и занимает меньше места на диске, так как не хранит значения `null`:

```sql
drop index if exists demo.users_external_id_idx;

create unique index if not exists users_external_id_idx on demo.users (external_id) where external_id is not null;
```

Перед созданием более строгого индекса на существующей таблице найдите и удалите уже добавленные дубликаты.
