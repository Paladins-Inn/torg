/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ProfilePurgeCommand.ReleasedReferences;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.port.out.ProfileReferencePort;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The images of a user profile before its purge (ADR-042, ADR-064): the portraits of its operatives are deleted on
 * behalf of the owner first, and the images that stay lose the owner afterwards. All data is synthetic.
 */
class ProfilePurgeImagesTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000a2");

    private final OperativePortraitPort images = mock(OperativePortraitPort.class);
    private final TitleImages titleImages = new TitleImages(images, mock(ImageReferencePort.class));

    @Test
    void theImagesLoseTheOwnerAfterThePortraitsWereDeleted() {
        String portrait = "/images/" + UUID.randomUUID();
        OperativePersistencePort operatives = mock(OperativePersistencePort.class);
        when(operatives.findByOwner(PROFILE)).thenReturn(List.of(Operative.builder().id(UUID.randomUUID()).version(1)
                .faction("syn-alpha").owner(PROFILE).name("Syn Active").portraitUrl(portrait).build()));
        when(operatives.save(any())).thenAnswer(call -> call.getArgument(0));
        ProfileReferencePort references = mock(ProfileReferencePort.class);
        when(references.release(any(), any(), any())).thenReturn(new ReleasedReferences(0, 0, 0, 0, 0));

        new ProfilePurgeService(operatives, titleImages, DcisEventPort.NONE, references, Clock.systemUTC())
                .pseudonymizeForPurge(PROFILE);

        InOrder order = inOrder(images);
        order.verify(images).delete(portrait, PROFILE);
        order.verify(images).releaseOwner(PROFILE);
    }

    @Test
    void theNumberOfReleasedImagesIsReturned() {
        when(images.releaseOwner(PROFILE)).thenReturn(3);

        assertThat(titleImages.releaseOwner(PROFILE)).isEqualTo(3);
    }
}
