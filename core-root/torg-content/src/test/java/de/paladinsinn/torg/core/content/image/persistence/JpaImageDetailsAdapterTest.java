/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.persistence;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/** The size and the framing of several images come from one query (ADR-042). */
class JpaImageDetailsAdapterTest {
    private final ImageEntityRepository repository = mock(ImageEntityRepository.class);
    private final JpaImagePersistenceAdapter adapter = new JpaImagePersistenceAdapter(repository,
            new ImageEntityMapperImpl());

    @Test
    void severalImagesNeedOneQuery() {
        UUID id = UUID.fromString("00000000-0000-4000-8000-000000000001");
        ImageDetails details = mock(ImageDetails.class);
        when(details.getId()).thenReturn(id);
        when(details.getWidth()).thenReturn(4);
        List<UUID> ids = List.of(id, UUID.fromString("00000000-0000-4000-8000-000000000002"));
        when(repository.findDetailsByIdIn(ids)).thenReturn(List.of(details));

        assertThat(adapter.findAllDetails(ids)).singleElement().satisfies(image -> {
            assertThat(image.getId()).isEqualTo(id);
            assertThat(image.getWidth()).isEqualTo(4);
            assertThat(image.getData()).isNull();
        });
        verify(repository).findDetailsByIdIn(ids);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void noImageNeedsNoQuery() {
        assertThat(adapter.findAllDetails(List.of())).isEmpty();
        verifyNoInteractions(repository);
    }
}
