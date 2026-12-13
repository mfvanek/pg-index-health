/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.fixtures.support.statements;

import java.util.List;

/**
 * Represents a database statement that creates indexes of different kinds for the duplicated and intersected indexes checks
 * and for the unique indexes containing another unique key check.
 * <ul>
 *     <li>Indexes on the same columns that are not duplicates of each other because they differ in access method,
 *     operator class, collation or sort order, and an index starting with another expression
 *     that does not intersect with the expression indexes.</li>
 *     <li>Intersected indexes on {@code accounts} and {@code clients}: an index with an include clause next to a unique constraint
 *     on the same key column (the unique one makes it redundant), an expression index that is a prefix of another index
 *     with a comma in its name, and an index whose include column is not in the longer index (so it is not intersected).</li>
 *     <li>Intersected indexes that must not be reported (tables {@code inter_*}): the index that would be dropped backs
 *     an exclusion constraint, is referenced by a foreign key or is the replica identity, or both indexes are unique
 *     and the longer one is "nulls not distinct" or immediate next to a deferrable one.</li>
 *     <li>Duplicated indexes that must not be reported (tables {@code dup_nnd} and {@code dup_deferred}):
 *     two unique indexes that differ in "nulls not distinct" or deferrability.</li>
 *     <li>Duplicated indexes where the index to keep sorts first by name (tables {@code dup_pk}, {@code dup_fk},
 *     {@code dup_repl} and {@code dup_uq}): a primary key next to a unique constraint, an index referenced by a foreign key,
 *     the replica identity index and a unique index next to a plain one.</li>
 *     <li>Unique indexes whose key columns contain another unique key in a different order (tables {@code inter_nnd},
 *     {@code inter_deferred} and {@code uq_repl}): reported when both are "nulls not distinct" or both are immediate;
 *     not reported when only the larger one is "nulls not distinct", when the larger one is immediate and the contained one
 *     is deferrable, or when the larger one is the replica identity.</li>
 * </ul>
 * <p>
 * Requires the custom collation {@code C.UTF-8} (see {@link CreateCustomCollationStatement}).
 */
public class CreateIndexesOfDifferentKindsStatement extends AbstractDbStatement {

    /**
     * Constructs a new instance of {@code CreateIndexesOfDifferentKindsStatement}.
     */
    public CreateIndexesOfDifferentKindsStatement() {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected List<String> getSqlToExecute() {
        return List.of(
            "create index if not exists i_accounts_account_number_hash on {schemaName}.accounts using hash(account_number)",
            "create index if not exists i_accounts_account_number_collate_c on {schemaName}.accounts (account_number collate {schemaName}.\"C.UTF-8\")",
            "create index if not exists i_accounts_account_number_desc on {schemaName}.accounts (account_number desc)",
            "create index if not exists i_clients_last_first on {schemaName}.clients (last_name, first_name)",
            "create index if not exists i_clients_last_name_hash on {schemaName}.clients using hash(last_name)",
            "create index if not exists i_clients_lower_last_name on {schemaName}.clients using btree(lower(last_name))",
            "create index if not exists i_clients_lower_last_name_ops on {schemaName}.clients using btree(lower(last_name) text_pattern_ops)",
            "create index if not exists i_clients_upper_first_name_last_name on {schemaName}.clients (upper(first_name), last_name)",
            "create index if not exists i_accounts_account_number_include_balance on {schemaName}.accounts (account_number) include (account_balance)",
            "create index if not exists \"i_clients_lower_last_name,first_name\" on {schemaName}.clients (lower(last_name), first_name)",
            "create index if not exists i_clients_last_name_include_email on {schemaName}.clients (last_name) include (email)",
            // intersected: the shorter index backs an exclusion constraint
            """
                create table if not exists {schemaName}.inter_excl(
                    during tsrange,
                    area box,
                    constraint inter_excl_no_overlap exclude using gist (during with &&)
                )""",
            "create index if not exists i_inter_excl_during_area on {schemaName}.inter_excl using gist (during, area)",
            // intersected: the redundant index is referenced by a foreign key (it is the only unique index on id when the foreign key is created)
            "create table if not exists {schemaName}.inter_fk(id int not null, x int)",
            "create unique index if not exists i_inter_fk_id_include_x on {schemaName}.inter_fk (id) include (x)",
            "create table if not exists {schemaName}.inter_fk_child(ref_id int references {schemaName}.inter_fk (id))",
            "create unique index if not exists i_inter_fk_id on {schemaName}.inter_fk (id)",
            // intersected: the redundant index is the replica identity
            "create table if not exists {schemaName}.inter_repl(id bigint primary key, tenant_id int not null)",
            "create unique index if not exists i_inter_repl_id_include_tenant on {schemaName}.inter_repl (id) include (tenant_id)",
            "alter table {schemaName}.inter_repl replica identity using index i_inter_repl_id_include_tenant",
            // intersected: both unique, the longer one is "nulls not distinct"
            "create table if not exists {schemaName}.inter_nnd(c int, d int)",
            "create unique index if not exists i_inter_nnd_c on {schemaName}.inter_nnd (c)",
            "create unique index if not exists i_inter_nnd_c_include_d on {schemaName}.inter_nnd (c) include (d) nulls not distinct",
            // unique containing another unique key: reported for i_inter_nnd_c_include_d (both "nulls not distinct"), not for i_inter_nnd_c
            "create unique index if not exists i_inter_nnd_d_c on {schemaName}.inter_nnd (d, c) nulls not distinct",
            // intersected: both unique, the shorter one is deferrable and the longer one is immediate
            "create table if not exists {schemaName}.inter_deferred(x int, d int, constraint inter_deferred_x_key unique (x) deferrable initially deferred)",
            "create unique index if not exists i_inter_deferred_x_include_d on {schemaName}.inter_deferred (x) include (d)",
            // unique containing another unique key: reported for i_inter_deferred_x_include_d (immediate), not for the deferrable constraint
            "create unique index if not exists i_inter_deferred_d_x on {schemaName}.inter_deferred (d, x)",
            // unique containing another unique key: not reported, the larger index is the replica identity
            "create table if not exists {schemaName}.uq_repl(id int primary key, x int not null)",
            "create unique index if not exists i_uq_repl_x_id on {schemaName}.uq_repl (x, id)",
            "alter table {schemaName}.uq_repl replica identity using index i_uq_repl_x_id",
            // duplicated: two unique indexes, only one is "nulls not distinct"
            "create table if not exists {schemaName}.dup_nnd(c int)",
            "create unique index if not exists i_dup_nnd_c on {schemaName}.dup_nnd (c)",
            "create unique index if not exists i_dup_nnd_c_nnd on {schemaName}.dup_nnd (c) nulls not distinct",
            // duplicated: a deferrable unique constraint and an immediate unique index
            "create table if not exists {schemaName}.dup_deferred(x int, constraint dup_deferred_x_key unique (x) deferrable)",
            "create unique index if not exists i_dup_deferred_x on {schemaName}.dup_deferred (x)",
            // duplicated: a primary key and a unique constraint (in create table the unique constraint would be ignored)
            "create table if not exists {schemaName}.dup_pk(id int primary key)",
            "alter table {schemaName}.dup_pk add constraint dup_pk_unique_id unique (id)",
            // duplicated: an index referenced by a foreign key (it is the only one when the foreign key is created)
            "create table if not exists {schemaName}.dup_fk(id int not null)",
            "create unique index if not exists i_dup_fk_id_a on {schemaName}.dup_fk (id)",
            "create table if not exists {schemaName}.dup_fk_child(ref_id int references {schemaName}.dup_fk (id))",
            "create unique index if not exists i_dup_fk_id_b on {schemaName}.dup_fk (id)",
            // duplicated: the replica identity index
            "create table if not exists {schemaName}.dup_repl(id int not null)",
            "create unique index if not exists i_dup_repl_id_a on {schemaName}.dup_repl (id)",
            "create unique index if not exists i_dup_repl_id_b on {schemaName}.dup_repl (id)",
            "alter table {schemaName}.dup_repl replica identity using index i_dup_repl_id_a",
            // duplicated: a unique index and a plain index
            "create table if not exists {schemaName}.dup_uq(a int)",
            "create unique index if not exists i_dup_uq_a_key on {schemaName}.dup_uq (a)",
            "create index if not exists i_dup_uq_a_plain on {schemaName}.dup_uq (a)"
        );
    }
}
