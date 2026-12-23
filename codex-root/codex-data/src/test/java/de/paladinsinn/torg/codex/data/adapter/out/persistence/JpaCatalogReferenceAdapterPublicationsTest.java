/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import de.paladinsinn.torg.codex.data.mapper.CatalogReferenceEntityMapper;
import de.paladinsinn.torg.codex.data.model.Publication;
import de.paladinsinn.torg.codex.data.repository.CosmRepository;
import de.paladinsinn.torg.codex.data.repository.PublicationRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Covers the publication lookups of {@link JpaCatalogReferenceAdapter} that the cosm and bulk tests do not reach.
 */
class JpaCatalogReferenceAdapterPublicationsTest {

    private final PublicationRepository publications = mock(PublicationRepository.class);
    private final JpaCatalogReferenceAdapter adapter = new JpaCatalogReferenceAdapter(
            mock(CosmRepository.class), publications, mock(CatalogReferenceEntityMapper.class));

    private Publication publication(UUID id, String name, String codexId) {
        Publication publication = mock(Publication.class);
        when(publication.getId()).thenReturn(id);
        when(publication.getName()).thenReturn(name);
        when(publication.getCodexId()).thenReturn(codexId);
        return publication;
    }

    @Test
    void publicationByCodexIdIsReducedToIdAndName() {
        UUID id = UUID.randomUUID();
        var publication = publication(id, "Synthetic Publication", "synthetic-codex");
        when(publications.findByCodexId("synthetic-codex")).thenReturn(Optional.of(publication));

        var reference = adapter.findPublicationByCodexId("synthetic-codex").orElseThrow();

        assertThat(reference.id()).isEqualTo(id);
        assertThat(reference.name()).isEqualTo("Synthetic Publication");
    }

    @Test
    void unknownCodexIdIsEmpty() {
        when(publications.findByCodexId("missing")).thenReturn(Optional.empty());

        assertThat(adapter.findPublicationByCodexId("missing")).isEmpty();
    }

    @Test
    void publicationsByProductIdCarryIdNameAndCodexId() {
        UUID id = UUID.randomUUID();
        var publication = publication(id, "Synthetic One", "synthetic-one");
        when(publications.findByProductId(7)).thenReturn(List.of(publication));

        assertThat(adapter.findPublicationsByProductId(7))
                .containsExactly(new CatalogPublicationReference(id, "Synthetic One", "synthetic-one"));
    }
}
