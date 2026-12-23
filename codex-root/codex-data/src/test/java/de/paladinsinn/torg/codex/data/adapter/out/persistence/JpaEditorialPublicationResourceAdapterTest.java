/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.data.model.EditorialPublicationResource;
import de.paladinsinn.torg.codex.data.model.Publication;
import de.paladinsinn.torg.codex.data.repository.EditorialPublicationResourceRepository;
import de.paladinsinn.torg.codex.data.repository.PublicationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests of the rejections of {@link JpaEditorialPublicationResourceAdapter} with stubbed repositories: invalid
 * resource identifiers and a second, different resource of an already registered publication. The persistence of
 * valid registrations is covered by {@link JpaEditorialPublicationResourceAdapterIT}.
 */
class JpaEditorialPublicationResourceAdapterTest {

    private final EditorialPublicationResourceRepository resources = mock(EditorialPublicationResourceRepository.class);
    private final PublicationRepository publications = mock(PublicationRepository.class);
    private final JpaEditorialPublicationResourceAdapter adapter =
            new JpaEditorialPublicationResourceAdapter(resources, publications);

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "syn#fragment"})
    void invalidResourceIdentifierIsRejected(String resource) {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> adapter.register(id, resource))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid resource identifier");
        verifyNoInteractions(resources, publications);
    }

    @Test
    void registrationWithADifferentResourceIsRejected() {
        UUID id = UUID.randomUUID();
        when(resources.findById(id)).thenReturn(Optional.of(
                new EditorialPublicationResource(new Publication(), "syn-resource-first")));

        assertThatThrownBy(() -> adapter.register(id, "syn-resource-second"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Publication already registered with a different resource");
        verify(resources, never()).save(any());
        verifyNoInteractions(publications);
    }
}
