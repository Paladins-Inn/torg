/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.security.LoginTimeZoneSource;
import de.paladinsinn.torg.dcis.api.profiles.SharedUserProfileDirectory;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileExtensionPersistencePort;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaUserProfileExtensionAdapter;
import de.paladinsinn.torg.dcis.data.repository.UserProfileBlacklistRepository;
import de.paladinsinn.torg.dcis.data.repository.UserProfileCommanderFactionRepository;
import de.paladinsinn.torg.dcis.web.BrowserTimeZone;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The wiring of the user profiles of the DCIS on torg-security (ADR-056, ADR-064): the DCIS data of the profiles get
 * their adapter, the directory of the DCIS read model reads the shared profiles, and the first login takes the time zone
 * of the browser. The roles at Keycloak belong to torg-security, which uses the client of the login.
 */
class UserProfileConfigurationTest {
    private final UserProfileConfiguration configuration = new UserProfileConfiguration();

    @Test
    void theDcisDataAndTheDirectoryAreWired() {
        JpaUserProfileExtensionAdapter extensions = configuration.userProfileExtensionAdapter(
                mock(UserProfileBlacklistRepository.class), mock(UserProfileCommanderFactionRepository.class));
        SharedUserProfileDirectory directory = configuration.userProfileDirectory(
                mock(UserProfilePersistencePort.class), mock(ProfileHistoryPersistencePort.class),
                mock(UserProfileExtensionPersistencePort.class), Clock.systemUTC());

        assertThat(extensions).isNotNull();
        assertThat(directory).isNotNull();
    }

    @Test
    void theFirstLoginTakesTheTimeZoneOfTheBrowser() {
        BrowserTimeZone browser = mock(BrowserTimeZone.class);
        when(browser.current()).thenReturn(Optional.of("Europe/Berlin"));

        LoginTimeZoneSource source = configuration.loginTimeZoneSource(browser);

        assertThat(source.current()).contains("Europe/Berlin");
    }
}
