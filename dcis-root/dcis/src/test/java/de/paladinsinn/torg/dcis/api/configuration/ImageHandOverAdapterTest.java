/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** The portrait of an assigned operative goes from the profile of the former to that of the new owner (ADR-042). */
class ImageHandOverAdapterTest {
    private static final UUID OWNER = UUID.fromString("0b000000-0000-4000-8000-0000000000a2");

    private final ImageCommand images = mock(ImageCommand.class);
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final ImageQuery query = mock(ImageQuery.class);
    private final ImageBackedPortraitAdapter adapter = new ImageBackedPortraitAdapter(images, profiles,
            query);

    @Test
    void theImageIsHandedOverOnBehalfOfTheUnprivilegedFormerOwner() {
        UserProfile former = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-syn", "syn-former",
                "SYN Former", null, Set.of(), Clock.systemUTC());
        UUID image = UUID.randomUUID();
        when(profiles.findById(former.getId())).thenReturn(Optional.of(former));

        adapter.handOver("/images/" + image, former.getId(), OWNER);

        verify(images).handOver(image, new ImageCaller(former.getId().toString(), "syn-former", false),
                OWNER.toString());
    }

    @Test
    void aCopyKeepsTheDataAndTheFramingAndLeavesTheImageAlone() {
        UserProfile former = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-syn", "syn-former",
                "SYN Former", null, Set.of(), Clock.systemUTC());
        when(profiles.findById(former.getId())).thenReturn(Optional.of(former));
        UUID original = UUID.randomUUID();
        UUID copy = UUID.randomUUID();
        byte[] data = {1, 2};
        Image image = Image.builder().id(original).owner(former.getId().toString()).data(data)
                .framing(ImageFraming.CENTRE).build();
        ImageCaller owner = new ImageCaller(OWNER.toString(), false);
        when(query.findById(original)).thenReturn(Optional.of(image));
        when(images.upload(data, owner)).thenReturn(Image.builder().id(copy).build());

        assertThat(adapter.copy("/images/" + original, former.getId(), OWNER)).contains("/images/" + copy);
        verify(images).frame(copy, ImageFraming.CENTRE, owner);

        when(query.findById(original)).thenReturn(Optional.of(image.toBuilder().framing(null).build()));
        assertThat(adapter.copy("/images/" + original, former.getId(), OWNER)).contains("/images/" + copy);
        verify(images, times(1)).frame(any(), any(), any());
        verify(images, never()).handOver(any(), any(), any());
        verify(images, never()).delete(any(), any());
    }

    @Test
    void anImageOfAnotherUserAndAMissingOneAreNotCopied() {
        UserProfile former = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-syn", "syn-former",
                "SYN Former", null, Set.of(), Clock.systemUTC());
        when(profiles.findById(former.getId())).thenReturn(Optional.of(former));
        UUID foreign = UUID.randomUUID();
        when(query.findById(foreign)).thenReturn(Optional.of(Image.builder().id(foreign).owner("somebody").build()));

        assertThat(adapter.copy("/images/" + foreign, former.getId(), OWNER)).isEmpty();
        assertThat(adapter.copy("/images/" + foreign, UUID.randomUUID(), OWNER)).as("no former profile").isEmpty();
        assertThat(adapter.copy("/images/" + UUID.randomUUID(), former.getId(), OWNER)).isEmpty();
        assertThat(adapter.copy("https://example.invalid/syn.png", former.getId(), OWNER)).isEmpty();
        verifyNoInteractions(images);
    }

    @Test
    void anExternalImageAndAnUnknownFormerOwnerChangeNothing() {
        adapter.handOver("https://example.invalid/syn.png", OWNER, OWNER);
        adapter.handOver("/images/" + UUID.randomUUID(), UUID.randomUUID(), OWNER);

        verifyNoInteractions(images);
    }
}
