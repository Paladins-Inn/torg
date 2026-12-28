/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.profiles;

import de.paladinsinn.torg.dcis.api.configuration.ProfilePurgeConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.ProfilePurgeCommand;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FormerProfilePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.port.out.ProfileReferencePort;
import de.paladinsinn.torg.dcis.application.service.TitleImages;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The steps of the DCIS in the purge of a closed user profile (ADR-064): the purge hooks and the cleanup of the former
 * tables. The scheduled job itself is tested in {@code torg-security}.
 */
class ProfilePurgeHooksTest {
    private static final UUID FIRST = UUID.fromString("00000000-0000-4000-8000-0000000000b1");
    private static final Instant NOW = Instant.parse("2030-01-31T10:00:00Z");

    private final FormerProfilePort formerProfiles = mock(FormerProfilePort.class);

    @Test
    void theHookOfTheFormerTablesDeletesTheCopyOfTheProfile() {
        when(formerProfiles.delete(FIRST)).thenReturn(1);

        new FormerProfilePurgeHook(formerProfiles).beforePurge(FIRST);

        verify(formerProfiles).delete(FIRST);
        assertThatNullPointerException().isThrownBy(() -> new FormerProfilePurgeHook(null));
    }

    @Test
    void theHookPseudonymizesTheProfileThroughTheUseCase() {
        ProfilePurgeCommand command = mock(ProfilePurgeCommand.class);

        new DcisProfilePurgeHook(command).beforePurge(FIRST);

        verify(command).pseudonymizeForPurge(FIRST);
        assertThatNullPointerException().isThrownBy(() -> new DcisProfilePurgeHook(null));
    }

    @Test
    void theConfigurationWiresTheUseCaseTheHooksAndTheCleanupOfTheFormerCopies() {
        ProfilePurgeConfiguration configuration = new ProfilePurgeConfiguration();

        assertThat(configuration.profileReferenceAdapter(mock(EntityManager.class))).isNotNull();
        ProfilePurgeCommand command = configuration.profilePurgeService(mock(OperativePersistencePort.class),
                new TitleImages(mock(OperativePortraitPort.class), mock(ImageReferencePort.class)),
                DcisEventPort.NONE, mock(ProfileReferencePort.class), Clock.systemUTC());
        assertThat(configuration.dcisProfilePurgeHook(command)).isNotNull();
        assertThat(configuration.formerProfileAdapter(mock(EntityManager.class))).isNotNull();
        assertThat(configuration.formerProfilePurgeHook(formerProfiles)).isNotNull();
        when(formerProfiles.deleteExpired(NOW)).thenReturn(2);
        assertThat(configuration.formerProfileCleanup(formerProfiles).cleanUp(NOW)).isEqualTo(2);
    }
}
