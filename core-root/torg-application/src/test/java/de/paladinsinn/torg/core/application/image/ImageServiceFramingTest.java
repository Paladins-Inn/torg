/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The size and the framing of an image in the use cases (ADR-042). */
class ImageServiceFramingTest {
    /** A synthetic PNG image of one pixel. */
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8DwHwAFBQIAX8jx0gAAAABJRU5ErkJggg==");
    private static final ImageFraming FRAMING = ImageFraming.of(ImageFramingMode.FRAME, 0.5, 0.5, 0.1, 0.1, 0.5, 0.5);

    private final ImagePersistencePort persistence = mock(ImagePersistencePort.class);
    private ImageService service;
    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new ImageService(persistence, new ImagePolicy(),
                Clock.fixed(Instant.parse("2026-12-27T12:00:00Z"), ZoneOffset.UTC));
        when(persistence.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void anUploadStoresTheSizeFromTheHeader() {
        Image image = service.upload(PNG, new ImageCaller("jane", false));

        assertThat(image.getWidth()).isEqualTo(1);
        assertThat(image.getHeight()).isEqualTo(1);
        assertThat(image.getFraming()).isNull();
    }

    @Test
    void anUploadWithoutAReadableSizeStoresNone() {
        byte[] signatureOnly = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3};

        Image image = service.upload(signatureOnly, new ImageCaller("jane", false));

        assertThat(image.getWidth()).isNull();
        assertThat(image.getHeight()).isNull();
    }

    @Test
    void theOwnerAndAPrivilegedUserSetTheFramingWithoutChangingTheImage() {
        Image stored = Image.builder().id(id).owner("jane").data(PNG).build();
        when(persistence.findById(id)).thenReturn(Optional.of(stored));

        service.frame(id, FRAMING, new ImageCaller("jane", false));
        service.frame(id, null, new ImageCaller("orga", true));

        ArgumentCaptor<Image> saved = ArgumentCaptor.forClass(Image.class);
        verify(persistence, org.mockito.Mockito.times(2)).save(saved.capture());
        assertThat(saved.getAllValues().get(0).getFraming()).isEqualTo(FRAMING);
        assertThat(saved.getAllValues().get(0).getData()).isEqualTo(PNG);
        assertThat(saved.getAllValues().get(1).getFraming()).isNull();
    }

    @Test
    void anotherUserMayNotFrameAndAMissingImageIsANoOp() {
        when(persistence.findById(id)).thenReturn(Optional.of(Image.builder().id(id).owner("jane").build()));
        assertThatThrownBy(() -> service.frame(id, FRAMING, new ImageCaller("joe", false)))
                .isInstanceOf(ImageAccessDeniedException.class);

        UUID missing = UUID.randomUUID();
        when(persistence.findById(missing)).thenReturn(Optional.empty());
        service.frame(missing, FRAMING, new ImageCaller("jane", false));
        verify(persistence, never()).save(any());
    }
}
