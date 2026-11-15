/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.characterization;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Detects the separately delivered (proprietary, git-ignored) catalog data. Tests that replay
 * fixtures captured from it are skipped when it is absent, e.g. in public CI (constitution:
 * proprietary fixtures). Behaviour that must also be proven in public CI uses seeded data instead.
 */
final class ProprietaryCatalogData {

    /** The Liquibase changelog that loads the proprietary catalog CSV files. */
    static final String LOAD_CHANGELOG = "db/load/torg-data-load.yaml";

    private ProprietaryCatalogData() {
    }

    static boolean present() {
        return ProprietaryCatalogData.class.getClassLoader().getResource(LOAD_CHANGELOG) != null;
    }

    static void assumePresent() {
        assumeTrue(present(), "proprietary catalog data (" + LOAD_CHANGELOG + ") is not available");
    }
}
