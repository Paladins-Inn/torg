/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.security.LoginTimeZoneSource;
import de.paladinsinn.torg.dcis.api.profiles.SharedUserProfileDirectory;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationBlacklistNotice;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileExtensionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.service.UserProfileService;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaUserProfileExtensionAdapter;
import de.paladinsinn.torg.dcis.data.repository.UserProfileBlacklistRepository;
import de.paladinsinn.torg.dcis.data.repository.UserProfileCommanderFactionRepository;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.web.BrowserTimeZone;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wiring of the user profiles of the DCIS (ADR-056, ADR-064). The shared user profiles of torg-security own the
 * profiles, the roles and their synchronisation with Keycloak, the login, the API keys, and the field encryption; its
 * auto-configuration wires them with the properties below {@code torg.security} and {@code torg.encryption}. The DCIS
 * adds the anti-corruption layer: the directory of its read model over the torg-security ports and the DCIS tables of
 * the blacklists and the commander factions, the use cases of these DCIS data, and the time zone of the browser for a
 * new profile.
 */
@Configuration(proxyBeanMethods = false)
public class UserProfileConfiguration {
    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param blacklists the Spring Data repository of the blacklists.
     * @param factions   the Spring Data repository of the commander factions.
     * @return the persistence adapter of the DCIS data of the profiles.
     */
    @Bean
    public JpaUserProfileExtensionAdapter userProfileExtensionAdapter(
            final UserProfileBlacklistRepository blacklists, final UserProfileCommanderFactionRepository factions) {
        return new JpaUserProfileExtensionAdapter(blacklists, factions);
    }

    /**
     * @param profiles   the persistence of the shared profiles (torg-security).
     * @param history    the history of the shared profiles (torg-security).
     * @param extensions the DCIS data of the profiles.
     * @param dcisClock  the clock.
     * @return the directory of the DCIS read model of the profiles.
     */
    @Bean
    public SharedUserProfileDirectory userProfileDirectory(
            final de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort profiles,
            final ProfileHistoryPersistencePort history, final UserProfileExtensionPersistencePort extensions,
            final Clock dcisClock) {
        return new SharedUserProfileDirectory(profiles, history, extensions, dcisClock);
    }

    /**
     * @param persistence  the directory of the profiles.
     * @param events       the domain events of the changes; their listeners write the history (ADR-053).
     * @param dcisClock    the clock.
     * @param catalog      the known factions.
     * @param arbitrations notes a new blacklist entry in the arbitrations, once they are wired (ADR-060).
     * @return the DCIS use cases of the profiles ({@code UserProfileQuery}, {@code UserProfileCommand}).
     */
    @Bean
    public UserProfileService userProfileService(
            final UserProfilePersistencePort persistence, final DcisEventPort events, final Clock dcisClock,
            final CatalogReferencePort catalog, final ObjectProvider<ArbitrationBlacklistNotice> arbitrations) {
        return new UserProfileService(persistence, new UserProfilePolicy(), events, dcisClock, catalog,
                arbitrations.getIfAvailable(() -> ArbitrationBlacklistNotice.NONE));
    }

    /**
     * @param browserTimeZone the time zone of the browser of the login request (ADR-044).
     * @return the time zone of a profile that the first login creates in torg-security.
     */
    @Bean
    public LoginTimeZoneSource loginTimeZoneSource(final BrowserTimeZone browserTimeZone) {
        return browserTimeZone::current;
    }
}
