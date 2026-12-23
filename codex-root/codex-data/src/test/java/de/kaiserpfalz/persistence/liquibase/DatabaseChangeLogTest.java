/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.kaiserpfalz.persistence.liquibase;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies the key delegating accessors of {@link DatabaseChangeLog}. */
class DatabaseChangeLogTest {

    @Test
    void accessorsReturnNullWithoutKey() {
        final DatabaseChangeLog entry = new DatabaseChangeLog();

        assertThat(entry.getId()).isNull();
        assertThat(entry.getAuthor()).isNull();
        assertThat(entry.getFilename()).isNull();
    }

    @Test
    void accessorsDelegateToTheKey() {
        final DatabaseChangeLogId key = new DatabaseChangeLogId();
        key.setId("2026-01-01-001-expand");
        key.setAuthor("tester");
        key.setFilename("db/changelog.yaml");
        final DatabaseChangeLog entry = new DatabaseChangeLog();
        entry.setChangeLogId(key);

        assertThat(entry.getId()).isEqualTo("2026-01-01-001-expand");
        assertThat(entry.getAuthor()).isEqualTo("tester");
        assertThat(entry.getFilename()).isEqualTo("db/changelog.yaml");
    }
}
