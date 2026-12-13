/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CodexHomeOverview;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.Publication;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.publication;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.source;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Edge cases of the landing-page overview: no wired publication area and publications without a Codex ID.
 */
class CodexOverviewServiceCoverageTest {

    @Test
    void withoutAPublicationSourceEverythingCountsAsUnlockedAndNoPublicationIsListed() {
        CodexOverviewService service = new CodexOverviewService(List.of(), () -> OwnedProducts.of(Set.of()));

        CodexHomeOverview overview = service.loadOverview();

        assertThat(overview.unlockedPercentage()).isEqualTo(100.0);
        assertThat(overview.ownedPublications()).isEmpty();
        assertThat(overview.missingPublications()).isEmpty();
        assertThat(overview.categories()).allSatisfy(summary -> assertThat(summary.accessibleCount()).isZero());
    }

    @Test
    void aPublicationWithoutCodexIdIsAlwaysMissingEvenForAnOwnerOfEverythingElse() {
        Publication owned = publication("core-rulebook", "Core Rulebook");
        Publication unregistered = new Publication(id("unregistered"), null, "Unregistered", 0, null, Set.of());
        CodexOverviewService service = new CodexOverviewService(
                List.of(source(CatalogArea.PUBLICATION, List.of(unregistered, owned))),
                () -> OwnedProducts.of(Set.of("core-rulebook")));

        CodexHomeOverview overview = service.loadOverview();

        assertThat(overview.ownedPublications()).containsExactly(owned);
        assertThat(overview.missingPublications()).containsExactly(unregistered);
        assertThat(overview.unlockedPercentage()).isEqualTo(50.0);
    }
}
