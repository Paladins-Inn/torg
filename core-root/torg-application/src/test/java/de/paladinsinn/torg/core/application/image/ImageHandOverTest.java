/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** One image goes to another owner with its data object, but only from the user who owns it (ADR-042). */
class ImageHandOverTest {
    private static final UUID ID = UUID.fromString("0c000000-0000-4000-8000-000000000001");
    private static final String FORMER = "0c000000-0000-4000-8000-0000000000a1";
    private static final String OWNER = "0c000000-0000-4000-8000-0000000000a2";

    private final ImagePersistencePort persistence = mock(ImagePersistencePort.class);
    private final ImageService service = new ImageService(persistence, new ImagePolicy(), Clock.systemUTC());

    @Test
    void theImageOfTheFormerOwnerGetsTheNewOne() {
        Image image = Image.builder().id(ID).owner(FORMER).contentType("image/png").data(new byte[] {1}).build();
        when(persistence.findById(ID)).thenReturn(Optional.of(image));

        assertThat(service.handOver(ID, new ImageCaller(FORMER, false), OWNER)).isTrue();

        ArgumentCaptor<Image> saved = ArgumentCaptor.forClass(Image.class);
        verify(persistence).save(saved.capture());
        assertThat(saved.getValue().getOwner()).isEqualTo(OWNER);
        assertThat(saved.getValue()).usingRecursiveComparison().ignoringFields("owner").isEqualTo(image);
    }

    @Test
    void theImageOfAnotherUserAndAMissingOneStay() {
        when(persistence.findById(ID)).thenReturn(Optional.of(Image.builder().id(ID).owner("somebody").build()));

        assertThat(service.handOver(ID, new ImageCaller(FORMER, false), OWNER)).isFalse();
        assertThat(service.handOver(ID, new ImageCaller(FORMER, true), OWNER)).as("privileged").isFalse();
        assertThat(service.handOver(UUID.randomUUID(), new ImageCaller(FORMER, false), OWNER)).isFalse();
        verify(persistence, never()).save(any());
    }
}
