/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.open;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Order guard (ADR-047): the open master includes the changesets of the schema master completely and in the same
 * order. The open data follows the schema, and the version changeset comes last.
 */
class OpenMasterOrderGuardTest {
    @Test
    void theOpenMasterHoldsTheSchemaChangesetsInTheirOrder() throws IOException {
        List<String> schema = ChangelogTree.changesets("db/changelog/dcis-schema.changelog-master.yaml");
        List<String> open = ChangelogTree.changesets("db/changelog/dcis-open.changelog-master.yaml");

        assertThat(schema).isNotEmpty();
        assertThat(open.subList(0, schema.size())).containsExactlyElementsOf(schema);
        assertThat(open.subList(schema.size(), open.size()))
                .containsExactly("db/changelog/2026-12-21-001-migrate.yaml|2026-12-21-001-migrate",
                        "db/changelog/2026-12-21-002-migrate.yaml|2026-12-21-002-migrate",
                        "db/changelog/2026-12-27-001-migrate.yaml|2026-12-27-001-migrate",
                        "db/changelog/2026-12-27-001-migrate.yaml|2026-12-27-002-migrate",
                        "db/changelog/2026-12-29-001-migrate.yaml|2026-12-29-001-migrate",
                        "db/changelog/2026-12-29-101-migrate.yaml|2026-12-29-101-migrate",
                        "db/changelog/2026-12-29-201-migrate.yaml|2026-12-29-201-migrate",
                        "db/changelog/2027-01-01-001-migrate.yaml|2027-01-01-001-migrate",
                        "db/changelog/dcis-data-open-version.yaml|dcis-data-open-version");
    }
}
