/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.api.security.ApiKeyRateLimiter;
import de.paladinsinn.torg.dcis.api.security.HmacApiKeyDigest;
import de.paladinsinn.torg.dcis.application.service.ApiKeyService;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaApiKeyPersistenceAdapter;
import de.paladinsinn.torg.dcis.data.crypto.FieldEncryptionProperties;
import de.paladinsinn.torg.dcis.data.mapper.ApiKeyEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.ApiKeyRepository;
import de.paladinsinn.torg.dcis.domain.model.ApiKeyDigest;
import de.paladinsinn.torg.dcis.domain.model.ApiKeyLifetime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Period;

/**
 * Wiring of the API keys of the user profiles (ADR-061): persistence, digest, rate limit, and use cases. The security filter chain of the
 * REST API uses the use case {@code ApiKeyLogin} ({@code DcisSecurityConfig}).
 */
@Configuration(proxyBeanMethods = false)
public class ApiKeyConfiguration {
    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @param history    the persistence of the history entries; joins the transaction of a change.
     * @return the persistence adapter of the API keys.
     */
    @Bean
    public JpaApiKeyPersistenceAdapter apiKeyPersistenceAdapter(
            final ApiKeyRepository repository, final ApiKeyEntityMapper mapper, final HistoryPersistencePort history) {
        return new JpaApiKeyPersistenceAdapter(repository, mapper, history);
    }

    /**
     * The keyed digest of the API keys (ADR-061): HMAC-SHA-256 with sub-keys derived from the mounted keys of the field
     * encryption (ADR-009).
     *
     * @param encryption the keys of the field encryption.
     * @return the digest of the API keys.
     */
    @Bean
    public ApiKeyDigest apiKeyDigest(final FieldEncryptionProperties encryption) {
        return new HmacApiKeyDigest(encryption.getKeys(), encryption.getCurrentKey());
    }

    /**
     * @param dcisClock the clock.
     * @return the rate limit of the API keys, counted in the memory of this pod.
     */
    @Bean
    public ApiKeyRateLimiter apiKeyRateLimiter(final Clock dcisClock) {
        return new ApiKeyRateLimiter(dcisClock);
    }

    /**
     * @param persistence       the persistence of the keys.
     * @param profiles          the persistence of the user profiles.
     * @param identityProvider  the roles and the account at Keycloak, for the role check of a key.
     * @param dcisClock         the clock.
     * @param roleCheckInterval how long the roles stored in a profile count for an API key before the DCIS checks them
     *                          at Keycloak again; 15 minutes by default.
     * @param dcisEvents        the port of the domain events.
     * @param standard          the maximum lifetime of a key with only {@code HANDLER}, {@code COMMANDER}, or no role;
     *                          two years by default.
     * @param privileged        the maximum lifetime of a key with {@code JUDGE}, {@code ADMIN}, or {@code ORGA}; three
     *                          months by default.
     * @param apiKeyDigest      the digest of the stored keys.
     * @return the use cases of the API keys ({@code ApiKeyQuery}, {@code ApiKeyCommand}, {@code ApiKeyLogin}); the
     *         secrets come from a cryptographically strong generator of their own.
     */
    @Bean
    public ApiKeyService apiKeyService(
            final ApiKeyPersistencePort persistence, final UserProfilePersistencePort profiles,
            final IdentityProviderRolePort identityProvider, final Clock dcisClock,
            @Value("${dcis.api-keys.role-check-interval:PT15M}") final Duration roleCheckInterval,
            final DcisEventPort dcisEvents,
            @Value("${dcis.api-keys.max-lifetime.standard:P2Y}") final Period standard,
            @Value("${dcis.api-keys.max-lifetime.privileged:P3M}") final Period privileged,
            final ApiKeyDigest apiKeyDigest) {
        return new ApiKeyService(persistence, profiles, identityProvider, new SecureRandom(), dcisClock,
                roleCheckInterval, dcisEvents, new ApiKeyLifetime(standard, privileged), apiKeyDigest);
    }
}
