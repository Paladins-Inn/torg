/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.test;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Order guard (ADR-047): the test master includes the changesets of the schema master completely and in the same
 * order, and applies the synthetic data after them and the version changeset last.
 */
class TestMasterOrderGuardTest {
    private static final String SCHEMA_MASTER = "db/changelog/cen-schema.changelog-master.yaml";
    private static final String TEST_MASTER = "db/changelog/cen-test.changelog-master.yaml";

    @Test
    void theTestMasterStartsWithAllSchemaChangesetsInTheirOrder() throws IOException {
        List<String> schema = ChangelogTree.changesets(SCHEMA_MASTER);
        List<String> test = ChangelogTree.changesets(TEST_MASTER);

        assertThat(schema).isNotEmpty();
        assertThat(test.subList(0, schema.size())).containsExactlyElementsOf(schema);
    }

    @Test
    void theSyntheticDataComesAfterTheSchema() throws IOException {
        List<String> schema = ChangelogTree.changesets(SCHEMA_MASTER);
        List<String> test = ChangelogTree.changesets(TEST_MASTER);

        assertThat(test.subList(schema.size(), test.size()))
                .containsExactly("db/load/cen-test-news.yaml|2026-12-27-001-test-data",
                        "db/changelog/cen-data-test-version.yaml|cen-data-test-version");
    }
}
