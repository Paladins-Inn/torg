/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import org.junit.jupiter.api.Test;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The replacement of the owner of images before the purge of a user profile (ADR-042, ADR-064). */
class ImageOwnerReplacementTest {
    @Test
    void theServiceReplacesTheOwnerInThePersistence() {
        ImagePersistencePort persistence = mock(ImagePersistencePort.class);
        when(persistence.replaceOwner("jane", "[deleted]")).thenReturn(3);

        assertThat(new ImageService(persistence, new ImagePolicy(), Clock.systemUTC())
                .replaceOwner("jane", "[deleted]")).isEqualTo(3);
    }
}
