/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.open;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Order guard (ADR-047): the open master includes the changesets of the schema master completely and in the same
 * order. DCIS has no open data yet, so nothing follows the schema.
 */
class OpenMasterOrderGuardTest {
    @Test
    void theOpenMasterHoldsTheSchemaChangesetsInTheirOrder() throws IOException {
        assertThat(ChangelogTree.changesets("db/changelog/dcis-open.changelog-master.yaml"))
                .isNotEmpty()
                .containsExactlyElementsOf(ChangelogTree.changesets("db/changelog/dcis-schema.changelog-master.yaml"));
    }
}
