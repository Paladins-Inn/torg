/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.test;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Order guard (ADR-047): the test master includes the changesets of the schema master completely and in the same
 * order, and applies the synthetic data after them and the version changeset last. The factions come before the
 * operatives, which name their faction; the user profiles and their copy into the shared user profiles of
 * {@code torg-security} (ADR-064) come before the operatives they own.
 */
class TestMasterOrderGuardTest {
    private static final String SCHEMA_MASTER = "db/changelog/dcis-schema.changelog-master.yaml";
    private static final String TEST_MASTER = "db/changelog/dcis-test.changelog-master.yaml";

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
                .containsExactly("db/load/dcis-test-cosms.yaml|2026-12-29-101-test-data",
                        "db/load/dcis-test-campaign-object.yaml|2026-12-29-201-test-data",
                        "db/load/dcis-test-factions.yaml|2026-12-21-001-test-data",
                        "db/load/dcis-test-user-profiles.yaml|2026-12-21-003-test-data",
                        "db/load/dcis-test-torg-user-profiles.yaml|2026-12-26-001-test-data",
                        "db/load/dcis-test-operatives.yaml|2026-12-16-001-test-data",
                        "db/load/dcis-test-campaign.yaml|2026-12-21-002-test-data",
                        "db/load/dcis-test-campaign.yaml|2026-12-29-301-test-data",
                        "db/changelog/dcis-data-test-version.yaml|dcis-data-test-version");
    }
}
