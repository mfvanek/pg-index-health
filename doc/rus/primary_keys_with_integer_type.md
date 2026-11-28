# Проверка наличия первичных ключей с генерируемыми значениями типа smallint/integer

Первичный ключ из одной колонки, значения которого генерируются автоматически
(identity-колонка, `serial`/`smallserial` или значение по умолчанию из последовательности через `nextval`),
должен иметь тип `bigint`, а не `smallint` или `integer`.

## Почему автоматически генерируемый первичный ключ должен быть bigint

- Диапазон `integer` ограничен 2 147 483 647 значениями, а `smallint` — всего 32 767.
  Когда диапазон исчерпан, вставка в таблицу перестаёт работать, и приложение падает.
- Перевод большой таблицы на `bigint` требует полной перезаписи таблицы под блокировкой `ACCESS EXCLUSIVE`
  и изменения типа всех колонок во внешних ключах, ссылающихся на эту таблицу.
- Проверка [sequence_overflow](sequence_overflow.md) срабатывает, только когда последовательность уже близка к пределу,
  а эта проверка обнаруживает проблему на этапе проектирования, когда исправление ничего не стоит.
- Из-за [выравнивания кортежей](https://postgrespro.ru/docs/postgresql/18/storage-page-layout#STORAGE-TUPLE-LAYOUT)
  использование `integer` вместо `bigint` зачастую не даёт никакой экономии места.

Первичные ключи без генерируемых значений (например, небольшие справочники с вручную назначенными идентификаторами) игнорируются.
Составные первичные ключи также игнорируются.

Первичные ключи с типами `serial`/`smallserial` дополнительно выявляются проверкой
[primary_keys_with_serial_types](primary_keys_with_serial_types.md) — это другая проблема.

См. также [prefer-bigint-over-int](https://squawkhq.com/docs/prefer-bigint-over-int)
и [prefer-bigint-over-smallint](https://squawkhq.com/docs/prefer-bigint-over-smallint).

## SQL запрос

- [primary_keys_with_integer_type.sql](https://github.com/mfvanek/pg-index-health-sql/blob/master/sql/primary_keys_with_integer_type.sql)

## Тип проверки

- **static** (может выполняться на пустой БД в компонентных\интеграционных тестах)

## Поддержка секционированных таблиц

Поддерживает секционированные таблицы.
Проверка выполняется на самой секционированной таблице (родительской). Отдельные секции (потомки) игнорируются.

## Скрипт для воспроизведения

```sql
create schema if not exists demo;

-- Плохо: identity-первичный ключ типа integer — проверка его покажет.
create table if not exists demo.bad_orders (
    id integer not null generated always as identity primary key,
    name text not null
);

-- Плохо: первичный ключ типа smallserial — проверка его покажет.
create table if not exists demo.bad_statuses (
    id smallserial not null primary key,
    name text not null
);

-- Плохо: первичный ключ типа integer со значением по умолчанию из отдельно созданной последовательности — проверка его покажет.
create sequence if not exists demo.bad_payments_seq;
create table if not exists demo.bad_payments (
    id integer not null primary key default nextval('demo.bad_payments_seq'),
    amount numeric(19, 2) not null
);

-- Хорошо: identity-первичный ключ типа bigint — проверка его не покажет.
create table if not exists demo.good_orders (
    id bigint not null generated always as identity primary key,
    name text not null
);

-- Хорошо: справочник с вручную назначенными идентификаторами — проверка его не покажет.
create table if not exists demo.currencies (
    id smallint not null primary key,
    code char(3) not null
);

-- Секционированная таблица с identity-первичным ключом типа integer.
-- Проверка покажет только родительскую таблицу, секции игнорируются.
create table if not exists demo.bad_events (
    id integer not null generated always as identity primary key,
    payload text
) partition by hash (id);

create table if not exists demo.bad_events_p0
    partition of demo.bad_events for values with (modulus 2, remainder 0);
create table if not exists demo.bad_events_p1
    partition of demo.bad_events for values with (modulus 2, remainder 1);
```

## Как исправить

Для новых таблиц всегда объявляйте автоматически генерируемые первичные ключи с типом `bigint`:

```sql
create table demo.good_orders (
    id bigint not null generated always as identity primary key,
    name text not null
);
```

Для существующей таблицы измените тип колонки на `bigint`.
Учтите, что это перезаписывает всю таблицу и удерживает блокировку `ACCESS EXCLUSIVE` на всё время операции,
поэтому для больших таблиц запланируйте технологическое окно или используйте онлайн-миграцию
(добавьте новую колонку `bigint`, заполните её порциями, затем поменяйте колонки местами).

```sql
-- Для identity-колонки тип связанной последовательности меняется автоматически
alter table demo.bad_orders
    alter column id type bigint;

-- Для колонки serial/smallserial последовательность создаётся с типом колонки (as integer/as smallint)
-- и её нужно изменить отдельно, иначе она останется ограничена старым типом
alter table demo.bad_statuses
    alter column id type bigint;
alter sequence demo.bad_statuses_id_seq as bigint;

-- Последовательность, созданная через create sequence без явного указания типа, уже имеет тип bigint,
-- поэтому достаточно изменить тип колонки
alter table demo.bad_payments
    alter column id type bigint;
```

Имя последовательности для колонки можно узнать через `pg_get_serial_sequence('demo.bad_statuses', 'id')`.

Не забудьте изменить тип всех колонок внешних ключей, ссылающихся на переводимый первичный ключ.
