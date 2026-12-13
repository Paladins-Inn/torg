/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.markup.spring;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.RequiredProductRef;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.BlockContentResolver.BlockContent;
import de.paladinsinn.torg.codex.domain.model.Publication;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Covers the reference-teaser outcome of {@link CatalogBlockContentResolver}: a cosm hidden from the caller is
 * rendered as a locked block exactly as the single DRM decision of {@link CatalogBrowseQuery#findDetail} reports it.
 */
class CatalogBlockContentResolverCoverageTest {

    @Test
    void referenceTeasersRenderAsLockedBlocksNamingTheRequiredProducts() {
        UUID id = UUID.randomUUID();
        var publication = new Publication(UUID.randomUUID(), "sourcebook-orrorsh", "Orrorsh Sourcebook", 1, null,
                Set.of(1));
        var browse = mock(CatalogBrowseQuery.class);
        when(browse.findDetail(CatalogArea.COSM, "orrorsh")).thenReturn(new CatalogDetailResult.ReferenceTeaser(
                CatalogArea.COSM, id, "Orrorsh", List.of(
                        new RequiredProductRef("sourcebook-orrorsh", Optional.of(publication)),
                        new RequiredProductRef("unregistered-book", Optional.empty()))));

        BlockContent content = new CatalogBlockContentResolver(browse).resolve("cosm", "orrorsh").orElseThrow();

        assertThat(content.locked()).isTrue();
        assertThat(content.title()).isEqualTo("Orrorsh");
        assertThat(content.detailPath()).isEqualTo(CatalogArea.COSM.detailPath(id.toString()));
        assertThat(content.fields()).isEmpty();
        assertThat(content.proseRawMarkup()).isNull();
        assertThat(content.requiredProductLabels()).containsExactly("Orrorsh Sourcebook", "unregistered-book");
    }
}
