/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.CatalogEntryReference;
import de.paladinsinn.torg.codex.data.mapper.CatalogReferenceEntityMapperImpl;
import de.paladinsinn.torg.codex.data.model.Cosm;
import de.paladinsinn.torg.codex.data.repository.CosmRepository;
import de.paladinsinn.torg.codex.data.repository.PublicationRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JpaCatalogReferenceAdapterTest {

    private final CosmRepository cosms = mock(CosmRepository.class);
    private final JpaCatalogReferenceAdapter adapter = new JpaCatalogReferenceAdapter(
            cosms, mock(PublicationRepository.class), new CatalogReferenceEntityMapperImpl());

    @Test
    void cosmReferenceCarriesIdNameAndProducts() {
        UUID id = UUID.randomUUID();
        Cosm cosm = mock(Cosm.class);
        when(cosm.getId()).thenReturn(id);
        when(cosm.getName()).thenReturn("Aysle");
        when(cosm.getProducts()).thenReturn(Set.of("sourcebook-aysle"));
        when(cosms.findBySlug("aysle")).thenReturn(Optional.of(cosm));

        assertThat(adapter.findCosmBySlug("aysle"))
                .contains(new CatalogEntryReference(id, "Aysle", Set.of("sourcebook-aysle")));
    }

    @Test
    void unknownSlugIsEmpty() {
        when(cosms.findBySlug("nowhere")).thenReturn(Optional.empty());

        assertThat(adapter.findCosmBySlug("nowhere")).isEmpty();
    }
}
