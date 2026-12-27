/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** An uploaded portrait goes to the new owner of the operative, or a copy of it if it is used elsewhere (ADR-042). */
class TitleImagesHandOverTest {
    private static final UUID FORMER = UUID.fromString("00000000-0000-4000-8000-0000000000e1");
    private static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-0000000000e2");

    private static final UUID OPERATIVE = UUID.fromString("00000000-0000-4000-8000-0000000000e3");

    private final OperativePortraitPort images = mock(OperativePortraitPort.class);
    private final ImageReferencePort references = mock(ImageReferencePort.class);
    private final TitleImages titleImages = new TitleImages(images, references);

    @Test
    void anImageThatOnlyTheOperativeUsesIsHandedOver() {
        String url = "/images/" + UUID.randomUUID();
        String written = "/images/" + url.substring(8).toUpperCase(Locale.ROOT);

        assertThat(titleImages.handOver(written, OPERATIVE, FORMER, OWNER)).isEqualTo(written);

        verify(images).handOver(url, FORMER, OWNER);
        verify(images, never()).copy(any(), any(), any());
    }

    @Test
    void aSharedImageStaysWithItsOwnerAndTheOperativeGetsACopy() {
        String url = "/images/" + UUID.randomUUID();
        String copy = "/images/" + UUID.randomUUID();
        when(references.isReferencedElsewhere(url, OPERATIVE)).thenReturn(true);
        when(images.copy(url, FORMER, OWNER)).thenReturn(Optional.of(copy));

        assertThat(titleImages.handOver(url, OPERATIVE, FORMER, OWNER)).isEqualTo(copy);

        verify(images, never()).handOver(any(), any(), any());
    }

    @Test
    void aSharedImageOfAThirdUserStaysAsItIs() {
        String url = "/images/" + UUID.randomUUID();
        when(references.isReferencedElsewhere(url, OPERATIVE)).thenReturn(true);
        when(images.copy(url, FORMER, OWNER)).thenReturn(Optional.empty());

        assertThat(titleImages.handOver(url, OPERATIVE, FORMER, OWNER)).isEqualTo(url);

        verify(images, never()).handOver(any(), any(), any());
    }

    @Test
    void noImageAnExternalOneAndNoFormerOwnerChangeNothing() {
        String external = "https://example.invalid/syn.png";
        String uploaded = "/images/" + UUID.randomUUID();

        assertThat(titleImages.handOver(null, OPERATIVE, FORMER, OWNER)).isNull();
        assertThat(titleImages.handOver(external, OPERATIVE, FORMER, OWNER)).isEqualTo(external);
        assertThat(titleImages.handOver(uploaded, OPERATIVE, null, OWNER)).isEqualTo(uploaded);

        verifyNoInteractions(images);
    }
}
