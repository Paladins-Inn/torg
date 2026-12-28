/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.api.profiles.SharedUserProfileDirectory;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileExtensionPersistencePort;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaUserProfileExtensionAdapter;
import de.paladinsinn.torg.dcis.data.repository.UserProfileBlacklistRepository;
import de.paladinsinn.torg.dcis.data.repository.UserProfileCommanderFactionRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The wiring of the user profiles of the DCIS on torg-security (ADR-056, ADR-064): the DCIS data of the profiles get
 * their adapter, and the directory of the DCIS read model reads the shared profiles. The roles at Keycloak belong to
 * torg-security, which uses the client of the login.
 */
class UserProfileConfigurationTest {
    private final UserProfileConfiguration configuration = new UserProfileConfiguration();

    @Test
    void theDcisDataAndTheDirectoryAreWired() {
        JpaUserProfileExtensionAdapter extensions = configuration.userProfileExtensionAdapter(
                mock(UserProfileBlacklistRepository.class), mock(UserProfileCommanderFactionRepository.class));
        SharedUserProfileDirectory directory = configuration.userProfileDirectory(
                mock(UserProfilePersistencePort.class), mock(UserProfileExtensionPersistencePort.class),
                Clock.systemUTC());

        assertThat(extensions).isNotNull();
        assertThat(directory).isNotNull();
    }
}
