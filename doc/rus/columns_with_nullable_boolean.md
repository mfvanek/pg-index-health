# Проверка наличия столбцов типа boolean, допускающих значение null

Столбец типа `boolean`, не объявленный как `not null`, может содержать три значения: `true`, `false` и `null`.
В большинстве случаев такой флаг с тремя состояниями — недосмотр: автор просто забыл добавить `not null` (и значение по умолчанию).

## Почему nullable boolean — это проблема

- Условия вида `where not is_active` или `where is_active = false` молча пропускают строки, в которых столбец равен `null`,
  потому что сравнение с `null` даёт `null`, а не `true`.
  Чтобы получить все «неактивные» строки, нужно писать `where is_active is not true`, о чём легко забыть.
- Агрегатные функции и фильтры вида `count(*) filter (where ...)` по той же причине могут давать неожиданные результаты:
  `count(*) filter (where is_active) + count(*) filter (where not is_active)` не равно `count(*)`.
- В приложении такой столбец отображается на nullable тип-обёртку (например, `Boolean` в Java),
  что может приводить к `NullPointerException` при автоматической распаковке (auto-unboxing).
- Смысл значения `null` нигде не определён: это может означать «неизвестно», «ещё не задано» или «не применимо».
  Разные части приложения могут интерпретировать его по-разному.

Если третье состояние действительно необходимо, используйте вместо `null` явный столбец статуса
(например, `text` с ограничением `check` или ссылку на таблицу-справочник).

## SQL запрос

- [columns_with_nullable_boolean.sql](https://github.com/mfvanek/pg-index-health-sql/blob/master/sql/columns_with_nullable_boolean.sql)

## Тип проверки

- **static** (может выполняться на пустой БД в компонентных\интеграционных тестах)

## Поддержка секционированных таблиц

Поддерживает секционированные таблицы.
Проверка выполняется на самой секционированной таблице (родительской). Отдельные секции (потомки) игнорируются.

## Скрипт для воспроизведения

```sql
create schema if not exists demo;

create table if not exists demo."bad-users"
(
    id bigint not null generated always as identity primary key,
    "is-active" boolean, -- nullable, проверка найдёт этот столбец
    is_blocked boolean null, -- nullable, проверка найдёт этот столбец
    is_admin boolean not null default false -- правильно, проверка не найдёт этот столбец
);

insert into demo."bad-users" ("is-active", is_blocked) values (true, false);
insert into demo."bad-users" ("is-active", is_blocked) values (false, null);
insert into demo."bad-users" ("is-active", is_blocked) values (null, null);

-- Возвращает только 1 строку вместо 2: строка с null молча пропускается
select * from demo."bad-users" where not "is-active";

-- Возвращает 2 строки, как и ожидается
select * from demo."bad-users" where "is-active" is not true;

-- Для секционированных таблиц.
-- Проверка найдёт только родительскую таблицу; секции игнорируются.
create table if not exists demo."bad-users-partitioned"
(
    id bigint not null generated always as identity,
    "is-active" boolean, -- nullable, проверка найдёт этот столбец
    is_admin boolean not null default false, -- правильно, проверка не найдёт этот столбец
    created_at timestamptz not null default current_timestamp,
    primary key (id, created_at)
) partition by range (created_at);

create table if not exists demo."bad-users-partitioned_default"
    partition of demo."bad-users-partitioned" default;
```

## Как исправить

Для новых таблиц объявляйте столбцы типа `boolean` как `not null`, как правило со значением по умолчанию:

```sql
create table demo.good_users
(
    id bigint not null generated always as identity primary key,
    is_active boolean not null default true
);
```

Для существующей таблицы сначала замените имеющиеся значения `null`, затем добавьте значение по умолчанию и ограничение `not null`:

```sql
update demo."bad-users" set "is-active" = false where "is-active" is null;

alter table demo."bad-users"
    alter column "is-active" set default false,
    alter column "is-active" set not null;
```

Учтите, что `set not null` сканирует всю таблицу под блокировкой `ACCESS EXCLUSIVE`.
Для больших таблиц сначала добавьте ограничение `check` с опцией `not valid` и провалидируйте его отдельно
(валидация удерживает только блокировку `SHARE UPDATE EXCLUSIVE`).
После этого `set not null` использует провалидированное ограничение и не сканирует таблицу:

```sql
alter table demo."bad-users"
    add constraint "bad-users_is-active_not_null" check ("is-active" is not null) not valid;

alter table demo."bad-users"
    validate constraint "bad-users_is-active_not_null";

alter table demo."bad-users"
    alter column "is-active" set not null;

alter table demo."bad-users"
    drop constraint "bad-users_is-active_not_null";
```

Если третье состояние действительно необходимо, замените столбец типа `boolean` явным столбцом статуса.
Не забудьте внести необходимые правки в приложение, работающее с БД.
