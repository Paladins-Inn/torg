/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.persistence;

import de.paladinsinn.torg.core.domain.image.Image;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JpaImagePersistenceAdapterTest {
    private final ImageEntityMapper mapper = new ImageEntityMapperImpl();
    @Mock
    private ImageEntityRepository repository;
    private JpaImagePersistenceAdapter adapter;
    private final UUID id = UUID.randomUUID();
    private final Image image = Image.builder().id(id).owner("jane").contentType("image/png").size(2)
            .sha256("abc").created(OffsetDateTime.parse("2026-12-14T10:00:00Z")).data(new byte[] {1, 2}).build();

    @BeforeEach
    void setUp() {
        adapter = new JpaImagePersistenceAdapter(repository, mapper);
    }

    @Test
    void savesTheMappedEntityAndReturnsTheDomainImage() {
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));

        var saved = adapter.save(image);

        var captor = ArgumentCaptor.forClass(ImageEntity.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(id);
        assertThat(captor.getValue().getOwner()).isEqualTo("jane");
        assertThat(captor.getValue().getContentType()).isEqualTo("image/png");
        assertThat(captor.getValue().getSize()).isEqualTo(2);
        assertThat(captor.getValue().getSha256()).isEqualTo("abc");
        assertThat(captor.getValue().getCreated()).isEqualTo(image.getCreated());
        assertThat(captor.getValue().getData()).containsExactly(1, 2);
        assertThat(saved).isEqualTo(image);
        assertThat(saved.getData()).containsExactly(1, 2);
        assertThat(saved.getOwner()).isEqualTo("jane");
    }

    @Test
    void findsById() {
        when(repository.findById(id)).thenReturn(Optional.of(mapper.toEntity(image)));
        when(repository.findById(UUID.fromString("00000000-0000-0000-0000-000000000000"))).thenReturn(Optional.empty());

        assertThat(adapter.findById(id)).contains(image);
        assertThat(adapter.findById(UUID.fromString("00000000-0000-0000-0000-000000000000"))).isEmpty();
    }

    @Test
    void deletesById() {
        adapter.deleteById(id);

        verify(repository).deleteById(id);
    }

    @Test
    void entitiesAreEqualByIdOnly() {
        var a = mapper.toEntity(image);
        var b = mapper.toEntity(image.toBuilder().owner("john").build());
        var other = mapper.toEntity(image.toBuilder().id(UUID.randomUUID()).build());

        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b).isNotEqualTo(other);
    }
}
