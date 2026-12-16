/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Results without tags carry an empty tag list (ADR-035). */
class CatalogResultTagsTest {

    @Test
    void missingTagsAreEmpty() {
        var browse = new CatalogBrowseResult(CatalogArea.SPELL, null, List.of(), 0, List.of(), Map.of(),
                CatalogFilterCriteria.empty(), null, null);
        var granted = new CatalogDetailResult.GrantedProductEntry(CatalogArea.SPELL, null, null, "slug", Map.of(),
                Map.of(), List.of(), null);
        var reference = new CatalogDetailResult.PublicReferenceEntry(CatalogArea.PUBLICATION, null, null, "slug", Map.of(),
                List.of(), Map.of(), List.of(), null);

        assertThat(browse.availableTags()).isEmpty();
        assertThat(granted.tags()).isEmpty();
        assertThat(reference.tags()).isEmpty();
        assertThat(new CatalogDetailResult.TagRef("magic", "Magic").path()).isEqualTo("Magic");
        assertThat(new CatalogDetailResult.GrantedProductEntry(CatalogArea.SPELL, null, null, "slug", Map.of(),
                Map.of(), List.of()).tags()).isEmpty();
    }
}
