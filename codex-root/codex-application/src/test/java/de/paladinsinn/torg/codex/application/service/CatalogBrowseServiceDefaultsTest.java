/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.out.EntryTagPort;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.access.EntryAccess;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CatalogBrowseServiceDefaultsTest {
    @Test
    void anUnknownEntryOfARestrictedSourceIsNotFound() {
        @SuppressWarnings("unchecked")
        RestrictedCatalogQuery<ProductBoundEntry> query = mock(RestrictedCatalogQuery.class);
        when(query.findByIdentifier("unknown")).thenReturn(new EntryAccess.Absent<>());

        assertThat(CatalogBrowseService.AreaSource.restricted(CatalogArea.SPELL, query).findByIdentifier("unknown"))
                .isInstanceOf(CatalogBrowseService.RawLookupResult.NotFound.class);
    }

    @Test
    void theEntryTagPortWithoutTaggingAssignsNothing() {
        assertThat(EntryTagPort.NONE.tagsOf(CatalogArea.SPELL, List.of(UUID.randomUUID()))).isEmpty();
    }
}
