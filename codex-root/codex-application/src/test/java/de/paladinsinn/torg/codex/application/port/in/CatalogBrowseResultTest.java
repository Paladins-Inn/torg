/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.PublicationSelection;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verifies the defaults of {@link CatalogBrowseResult}. */
class CatalogBrowseResultTest {

    @Test
    void legacyConstructorSelectsNoPublication() {
        var result = new CatalogBrowseResult(CatalogArea.PERK, null, List.of(), 0, List.of(), Map.of(),
                CatalogFilterCriteria.empty());

        assertThat(result.publicationSelection()).isInstanceOf(PublicationSelection.None.class);
        assertThat(result.area()).isEqualTo(CatalogArea.PERK);
    }

    @Test
    void missingSelectionDefaultsToNoneWhileAGivenOneIsKept() {
        var none = new CatalogBrowseResult(CatalogArea.PERK, null, List.of(), 0, List.of(), Map.of(),
                CatalogFilterCriteria.empty(), null);
        var unavailable = new CatalogBrowseResult(CatalogArea.PERK, null, List.of(), 0, List.of(), Map.of(),
                CatalogFilterCriteria.empty(), new PublicationSelection.Unavailable());

        assertThat(none.publicationSelection()).isInstanceOf(PublicationSelection.None.class);
        assertThat(unavailable.publicationSelection()).isInstanceOf(PublicationSelection.Unavailable.class);
    }

    @Test
    void selectedPublicationRequiresAnIdAndDefaultsItsName() {
        UUID id = UUID.randomUUID();

        assertThat(new PublicationSelection.Selected(id, null).displayName()).isEmpty();
        assertThat(new PublicationSelection.Selected(id, "Core").displayName()).isEqualTo("Core");
        assertThatThrownBy(() -> new PublicationSelection.Selected(null, "Core"))
                .isInstanceOf(NullPointerException.class);
    }
}
