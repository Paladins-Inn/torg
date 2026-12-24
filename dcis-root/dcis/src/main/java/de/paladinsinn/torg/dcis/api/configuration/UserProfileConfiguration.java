/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.api.keycloak.KeycloakAdminProperties;
import de.paladinsinn.torg.dcis.api.keycloak.KeycloakAdminRoleAdapter;
import de.paladinsinn.torg.dcis.api.keycloak.UnconfiguredRoleAdapter;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationBlacklistNotice;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.service.HistoryService;
import de.paladinsinn.torg.dcis.application.service.UserProfileService;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaUserProfilePersistenceAdapter;
import de.paladinsinn.torg.dcis.data.mapper.UserProfileEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.UserProfileRepository;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.security.KeycloakGroupAuthoritiesMapper;
import de.paladinsinn.torg.dcis.security.BearerTokenProfileResolver;
import de.paladinsinn.torg.dcis.security.UserProfileSyncAuthoritiesMapper;
import de.paladinsinn.torg.dcis.web.BrowserTimeZone;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Clock;

/**
 * Wiring of the user profiles (ADR-056): persistence, the roles at Keycloak, the use cases, and the session start of
 * the OIDC login.
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(KeycloakAdminProperties.class)
public class UserProfileConfiguration {
    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @param history    the persistence of the history entries; joins the transaction of a change.
     * @return the persistence adapter of the user profiles.
     */
    @Bean
    public JpaUserProfilePersistenceAdapter userProfilePersistenceAdapter(
            final UserProfileRepository repository, final UserProfileEntityMapper mapper,
            final HistoryPersistencePort history) {
        return new JpaUserProfilePersistenceAdapter(repository, mapper, history);
    }

    /**
     * @param properties      the admin client.
     * @param roleGroupParent the parent group of the role groups; empty for top-level groups.
     * @param dcisClock       the clock of the token expiry.
     * @return the roles at Keycloak; without a configured admin client, every call fails and no role changes.
     */
    @Bean
    public IdentityProviderRolePort identityProviderRolePort(
            final KeycloakAdminProperties properties,
            @Value("${dcis.security.role-group-parent:}") final String roleGroupParent,
            final Clock dcisClock) {
        if (!properties.isConfigured()) {
            log.warn("No Keycloak admin client configured; roles of user profiles can not be changed.");
            return new UnconfiguredRoleAdapter();
        }
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(properties.getTimeout()).build());
        requests.setReadTimeout(properties.getTimeout());
        log.info("Keycloak admin client configured for role changes.");
        return new KeycloakAdminRoleAdapter(RestClient.builder().requestFactory(requests).build(),
                properties.getIssuer(), properties.getClientId(), properties.getClientSecret(), roleGroupParent,
                dcisClock);
    }

    /**
     * @param persistence      the persistence of the profiles.
     * @param identityProvider the roles at Keycloak.
     * @param history          the history use cases.
     * @param dcisClock        the clock.
     * @param catalog          the known factions.
     * @param events           the publisher of the domain events; a lost role {@code JUDGE} releases the judge from
     *                         the arbitrations (ADR-060).
     * @param arbitrations     notes a new blacklist entry in the arbitrations, once they are wired (ADR-060).
     * @return the user profile use cases ({@code UserProfileQuery}, {@code UserProfileCommand},
     *         {@code UserProfileLogin}).
     */
    @Bean
    public UserProfileService userProfileService(
            final UserProfilePersistencePort persistence, final IdentityProviderRolePort identityProvider,
            final HistoryService history, final Clock dcisClock, final CatalogReferencePort catalog,
            final DcisEventPort events, final ObjectProvider<ArbitrationBlacklistNotice> arbitrations) {
        return new UserProfileService(persistence, identityProvider, new UserProfilePolicy(), history, dcisClock,
                catalog, events, arbitrations.getIfAvailable(() -> ArbitrationBlacklistNotice.NONE));
    }

    /**
     * @param groups            the mapper of the Keycloak groups.
     * @param profiles          the use case of the session start.
     * @param userNameAttribute the claim that names the user at the login.
     * @param browserTimeZone   the time zone of the browser of the login request, the zone of a new profile
     *                          (ADR-044).
     * @return the mapper of the OIDC login that synchronizes the user profile.
     */
    @Bean
    public UserProfileSyncAuthoritiesMapper userProfileSyncAuthoritiesMapper(
            final KeycloakGroupAuthoritiesMapper groups, final UserProfileService profiles,
            @Value("${spring.security.oauth2.client.provider.sso.user-name-attribute:preferred_username}")
            final String userNameAttribute,
            final BrowserTimeZone browserTimeZone) {
        return new UserProfileSyncAuthoritiesMapper(groups, profiles, userNameAttribute, browserTimeZone::current);
    }

    /**
     * @param profiles the use case of the sign-in.
     * @return the resolver of the user profiles of the bearer tokens of the REST API (ADR-056).
     */
    @Bean
    public BearerTokenProfileResolver bearerTokenProfileResolver(final UserProfileService profiles) {
        return new BearerTokenProfileResolver(profiles);
    }
}
