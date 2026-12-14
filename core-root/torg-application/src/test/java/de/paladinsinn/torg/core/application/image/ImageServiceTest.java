/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImageServiceTest {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2};
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-14T10:00:00Z"), ZoneOffset.UTC);

    @Mock
    private ImagePersistencePort persistence;
    private ImageService service;

    @BeforeEach
    void setUp() {
        service = new ImageService(persistence, new ImagePolicy(), CLOCK);
    }

    @Test
    void uploadComputesTypeSizeChecksumOwnerAndTimestamp() {
        when(persistence.save(any())).thenAnswer(call -> call.getArgument(0));

        var saved = service.upload(PNG, new ImageCaller("jane", false));

        var captor = ArgumentCaptor.forClass(Image.class);
        verify(persistence).save(captor.capture());
        assertThat(captor.getValue()).isSameAs(saved);
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getOwner()).isEqualTo("jane");
        assertThat(saved.getContentType()).isEqualTo("image/png");
        assertThat(saved.getSize()).isEqualTo(PNG.length);
        assertThat(saved.getSha256()).hasSize(64).matches("[0-9a-f]+");
        assertThat(saved.getCreated()).isEqualTo(OffsetDateTime.parse("2026-12-14T10:00:00Z"));
        assertThat(saved.getData()).isEqualTo(PNG).isNotSameAs(PNG);
    }

    @Test
    void uploadRejectsInvalidImagesWithTheViolations() {
        assertThatThrownBy(() -> service.upload("<svg/>".getBytes(), new ImageCaller("jane", false)))
                .isInstanceOfSatisfying(InvalidImageException.class,
                        e -> assertThat(e.violations()).isNotEmpty())
                .hasMessageContaining("Invalid image");
        verify(persistence, never()).save(any());
    }

    @Test
    void findByIdDelegates() {
        var id = UUID.randomUUID();
        var image = Image.builder().id(id).owner("jane").build();
        when(persistence.findById(id)).thenReturn(Optional.of(image));

        assertThat(service.findById(id)).containsSame(image);
    }

    @Test
    void ownerMayDelete() {
        var id = UUID.randomUUID();
        when(persistence.findById(id)).thenReturn(Optional.of(Image.builder().id(id).owner("jane").build()));

        service.delete(id, new ImageCaller("jane", false));

        verify(persistence).deleteById(id);
    }

    @Test
    void privilegedCallerMayDeleteForeignImages() {
        var id = UUID.randomUUID();
        when(persistence.findById(id)).thenReturn(Optional.of(Image.builder().id(id).owner("jane").build()));

        service.delete(id, new ImageCaller("orga", true));

        verify(persistence).deleteById(id);
    }

    @Test
    void otherUsersMayNotDelete() {
        var id = UUID.randomUUID();
        when(persistence.findById(id)).thenReturn(Optional.of(Image.builder().id(id).owner("jane").build()));

        assertThatThrownBy(() -> service.delete(id, new ImageCaller("john", false)))
                .isInstanceOf(ImageAccessDeniedException.class);
        verify(persistence, never()).deleteById(any());
    }

    @Test
    void deletingAMissingImageIsANoOp() {
        var id = UUID.randomUUID();
        when(persistence.findById(id)).thenReturn(Optional.empty());

        service.delete(id, new ImageCaller("john", false));

        verify(persistence, never()).deleteById(any());
    }

    @Test
    void checksumIsHexSha256() {
        assertThat(ImageService.sha256("abc".getBytes()))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void unavailableDigestAlgorithmIsReported() {
        assertThatThrownBy(() -> ImageService.digest("NOPE", new byte[0]))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("NOPE");
    }
}
