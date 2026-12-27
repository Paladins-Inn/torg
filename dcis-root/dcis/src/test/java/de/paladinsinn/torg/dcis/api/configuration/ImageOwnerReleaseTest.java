/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The release of the images of a user profile before its purge (ADR-042, ADR-064). All data is synthetic. */
class ImageOwnerReleaseTest {
    private final ImageCommand images = mock(ImageCommand.class);
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final ImageBackedPortraitAdapter adapter = new ImageBackedPortraitAdapter(images, profiles,
            mock(ImageQuery.class));

    @Test
    void theProfileAndItsTransitionalUserNameLeaveTheImages() {
        UserProfile profile = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-syn", "syn-leaving",
                "SYN Leaving", null, Set.of(), Clock.systemUTC());
        when(profiles.findById(profile.getId())).thenReturn(Optional.of(profile));
        when(images.replaceOwner(profile.getId().toString(), ImageCaller.NOBODY)).thenReturn(2);
        when(images.replaceOwner("syn-leaving", ImageCaller.NOBODY)).thenReturn(1);

        assertThat(adapter.releaseOwner(profile.getId())).isEqualTo(3);
    }

    @Test
    void aUserNameInTheFormOfAnIdReleasesNoImagesOfThatProfile() {
        String other = UUID.randomUUID().toString();
        UserProfile profile = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-syn", other,
                "SYN Leaving", null, Set.of(), Clock.systemUTC());
        when(profiles.findById(profile.getId())).thenReturn(Optional.of(profile));

        adapter.releaseOwner(profile.getId());

        verify(images, times(1)).replaceOwner(any(), any());
        verify(images).replaceOwner(profile.getId().toString(), ImageCaller.NOBODY);
    }

    @Test
    void withoutAProfileOnlyTheIdIsReleased() {
        UUID unknown = UUID.randomUUID();
        when(profiles.findById(unknown)).thenReturn(Optional.empty());

        assertThat(adapter.releaseOwner(unknown)).isZero();
        verify(images, times(1)).replaceOwner(any(), eq(ImageCaller.NOBODY));
    }
}
