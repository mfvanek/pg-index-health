/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health
 *
 * This file is a part of "pg-index-health" - an embeddable schema linter for PostgreSQL
 * that detects common anti-patterns and promotes best practices.
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.core.utils;

import io.github.mfvanek.pg.model.fixtures.support.TestUtils;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static io.github.mfvanek.pg.core.utils.NamedParametersParser.parse;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("fast")
class NamedParametersParserTest {

    @Test
    void privateConstructor() {
        assertThatThrownBy(() -> TestUtils.invokePrivateConstructor(NamedParametersParser.class))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @SuppressWarnings("ConstantConditions")
    @Test
    void withInvalidArguments() {
        assertThatThrownBy(() -> parse(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("originalSqlQuery cannot be null");
        assertThatThrownBy(() -> parse(""))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("originalSqlQuery cannot be blank");
        assertThatThrownBy(() -> parse("   "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("originalSqlQuery cannot be blank");
    }

    @Test
    void parseWithoutNamedParams() {
        assertThat(parse("select * from orders;"))
            .isEqualTo("select * from orders;");
        assertThat(parse("select * from accounts where account_number = ?"))
            .isEqualTo("select * from accounts where account_number = ?");
    }

    @Test
    void parseWithSingleLineComment() {
        assertThat(parse("select * from accounts --test"))
            .isEqualTo("select * from accounts --test");
        assertThat(parse("select * from accounts where account_number = ? --test"))
            .isEqualTo("select * from accounts where account_number = ? --test");
        assertThat(parse("select * from clients where id = :p_id --test\n and name = :p_name"))
            .isEqualTo("select * from clients where id = ? --test\n and name = ?");
        assertThat(parse("select * from clients --where id = :p_id\n where id = :p"))
            .isEqualTo("select * from clients --where id = :p_id\n where id = ?");
    }

    @Test
    void parseWithMultiLineComment() {
        assertThat(parse("select * from /* test \ncomment */ accounts"))
            .isEqualTo("select * from /* test \ncomment */ accounts");
        assertThat(parse("select * from /* test \n:comment */ accounts where id = :p_id;"))
            .isEqualTo("select * from /* test \n:comment */ accounts where id = ?;");
        assertThat(parse("select /*/ :p */ 1"))
            .isEqualTo("select /*/ :p */ 1");
        assertThat(parse("select 2 /* c */*3, :p"))
            .isEqualTo("select 2 /* c */*3, ?");
    }

    @Test
    void parseWithTrailingOperator() {
        assertThat(parse("select 8 / 4 /"))
            .isEqualTo("select 8 / 4 /");
        assertThat(parse("select 2 - 1 -"))
            .isEqualTo("select 2 - 1 -");
        assertThat(parse("select 1 /* unterminated * comment *"))
            .isEqualTo("select 1 /* unterminated * comment *");
    }

    @Test
    void parseWithQuotes() {
        assertThat(parse("select id as \"counter\" from orders where name = 'test';"))
            .isEqualTo("select id as \"counter\" from orders where name = 'test';");
        assertThat(parse("select id as \"counter\" from orders where name = :p_name;"))
            .isEqualTo("select id as \"counter\" from orders where name = ?;");
        assertThat(parse("select ':p', \"col:p\", 'it''s :p', \"a\"\"b:p\" from orders where id = :p_id;"))
            .isEqualTo("select ':p', \"col:p\", 'it''s :p', \"a\"\"b:p\" from orders where id = ?;");
        assertThat(parse("select '--', '/*', \"a--b\" from orders where id = :p_id;"))
            .isEqualTo("select '--', '/*', \"a--b\" from orders where id = ?;");
    }

    @Test
    void parseWithDoubleColon() {
        assertThat(parse("select id::text from orders where id < 10::bigint"))
            .isEqualTo("select id::text from orders where id < 10::bigint");
        assertThat(parse("select * from accounts where account_number = ?::text"))
            .isEqualTo("select * from accounts where account_number = ?::text");
        assertThat(parse("select * from accounts where account_number = :p_num::text"))
            .isEqualTo("select * from accounts where account_number = ?::text");
        assertThat(parse("select c.* from clients c where c.first_name = :p_name::text and c.last_name = :p_surname::text;"))
            .isEqualTo("select c.* from clients c where c.first_name = ?::text and c.last_name = ?::text;");
    }

    @Test
    void parseWithInvalidNameAfterDoubleColon() {
        assertThat(parse("select * from accounts where account_number = :p_num:::text"))
            .isEqualTo("select * from accounts where account_number = ?::?");
    }

    @Test
    void parseWithInvalidNameAfterColon() {
        assertThat(parse("select * from accounts where account_number = :p%num::text"))
            .isEqualTo("select * from accounts where account_number = ?%num::text");
    }

    @Test
    void parseWithColonInTheEnd() {
        assertThat(parse("select * from accounts where account_number = :"))
            .isEqualTo("select * from accounts where account_number = :");
        assertThat(parse("select * from accounts where account_number = :%"))
            .isEqualTo("select * from accounts where account_number = :%");
        assertThat(parse("select * from accounts where account_number = :p"))
            .isEqualTo("select * from accounts where account_number = ?");
    }

    @Test
    void parseWithArraySlice() {
        assertThat(parse("select schedule[1:2][1:1] from sal_emp where name = 'Bill';"))
            .isEqualTo("select schedule[1:2][1:1] from sal_emp where name = 'Bill';");

        assertThat(parse("select schedule[1:2][1:1] from sal_emp where name = :name_param::text;"))
            .isEqualTo("select schedule[1:2][1:1] from sal_emp where name = ?::text;");

        assertThat(parse("inner join pg_catalog.pg_attribute as col on i.indrelid = col.attrelid and col.attnum = any((string_to_array(i.indkey::text, ' ')::int2[])[:i.indnkeyatts])"))
            .isEqualTo("inner join pg_catalog.pg_attribute as col on i.indrelid = col.attrelid and col.attnum = any((string_to_array(i.indkey::text, ' ')::int2[])[:i.indnkeyatts])");
    }
}
