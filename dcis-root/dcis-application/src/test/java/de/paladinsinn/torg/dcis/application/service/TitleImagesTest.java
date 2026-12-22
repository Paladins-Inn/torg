/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The rules of the title images and portraits (ADR-042): what a change may attach and when a replaced image goes. All
 * urls and ids are synthetic.
 */
class TitleImagesTest {
    private static final String UPLOAD = "/images/0000000a-000b-400c-800d-0000000000f1";
    private static final String EXTERNAL = "https://images.example.invalid/a.png";
    private static final UUID OWNER = UUID.fromString("90000000-0000-4000-8000-0000000000f2");

    private final OperativePortraitPort images = mock(OperativePortraitPort.class);
    private final ImageReferencePort references = mock(ImageReferencePort.class);

    @Test
    void externalUnchangedAndMissingImagesNeedNoOwner() {
        assertThat(TitleImages.violationsOfAttached(images, null, null, OWNER)).isEmpty();
        assertThat(TitleImages.violationsOfAttached(images, UPLOAD, UPLOAD, OWNER)).isEmpty();
        assertThat(TitleImages.violationsOfAttached(images, null, EXTERNAL, OWNER)).isEmpty();
        verifyNoInteractions(images);
    }

    @Test
    void anUploadNeedsOneOfTheOwners() {
        when(images.isUploadedBy(UPLOAD, OWNER)).thenReturn(true);

        assertThat(TitleImages.violationsOfAttached(images, null, UPLOAD, null, OWNER)).isEmpty();
        assertThat(TitleImages.violationsOfAttached(images, null, UPLOAD, UUID.randomUUID()))
                .containsExactly(Violation.of("imageUrl", Violation.IMAGE_FOREIGN));
        assertThat(TitleImages.violationsOfAttached(images, null, UPLOAD))
                .containsExactly(Violation.of("imageUrl", Violation.IMAGE_FOREIGN));
    }

    @Test
    void onlyAReplacedUnusedUploadIsDeleted() {
        TitleImages.dropReplaced(images, references, null, UPLOAD, OWNER);
        TitleImages.dropReplaced(images, references, UPLOAD, UPLOAD.toUpperCase(java.util.Locale.ROOT)
                .replace("/IMAGES/", "/images/"), OWNER);
        TitleImages.dropReplaced(images, references, EXTERNAL, null, OWNER);
        verifyNoInteractions(images, references);

        when(references.isReferenced(UPLOAD)).thenReturn(true);
        TitleImages.dropReplaced(images, references, UPLOAD, null, OWNER);
        verifyNoInteractions(images);

        when(references.isReferenced(UPLOAD)).thenReturn(false);
        TitleImages.dropReplaced(images, references, UPLOAD, EXTERNAL, OWNER, null, OWNER);
        verify(images).delete(UPLOAD, OWNER);
    }
}
