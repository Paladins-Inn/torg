/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.out.UserProfileEventPublisher;
import de.paladinsinn.torg.core.security.application.service.ApiKeyRateLimiter;
import de.paladinsinn.torg.core.security.application.service.FieldEncryption;
import de.paladinsinn.torg.core.security.application.service.HmacSecretDigest;
import de.paladinsinn.torg.core.security.domain.ApiKeyFormat;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;
import de.paladinsinn.torg.core.security.domain.AttributeAccess;
import de.paladinsinn.torg.core.security.domain.AttributeType;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import de.paladinsinn.torg.core.security.domain.RolePolicy;
import de.paladinsinn.torg.core.security.domain.SecretDigest;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.security.persistence.TorgSecurityPersistenceConfiguration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Wires the shared security function (ADR-064) when {@code torg.security.enabled} is {@code true}. The application
 * includes {@code db/changelog/torg-security/torg-security.changelog.yaml} in its schema master and configures its role
 * catalogue and role policy below {@code torg.security}, the keys below {@code torg.encryption}, and the groups below
 * {@code kp.sso}. The start fails if the configuration is incomplete: no admin role in the catalogue, a malformed
 * role, extension, or API key marker, or no current encryption key (fail fast).
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = TorgSecurityProperties.PREFIX, name = "enabled", havingValue = "true")
@EnableConfigurationProperties({TorgSecurityProperties.class, TorgEncryptionProperties.class, KpSsoProperties.class})
// The persistence of the profiles, API keys, link codes, and history: entity and repository scans and adapters;
// the use cases in their transactions; the scheduled purge of closed profiles; the Spring Security building blocks and
// the Keycloak adapter (no security filter chain).
@Import({TorgSecurityPersistenceConfiguration.class, TorgHistoryConfiguration.class,
        TorgSecurityServiceConfiguration.class, TorgProfilePurgeConfiguration.class,
        TorgSecuritySpringSecurityConfiguration.class, TorgSecurityWebConfiguration.class,
        TorgSecurityApiConfiguration.class})
public class TorgSecurityAutoConfiguration {
    /** The bean name of the digest of the API keys. */
    public static final String API_KEY_DIGEST = "torgApiKeyDigest";
    /** The bean name of the digest of the Discord ids. */
    public static final String DISCORD_ID_DIGEST = "torgDiscordIdDigest";
    /** The bean name of the digest of the link codes. */
    public static final String LINK_CODE_DIGEST = "torgLinkCodeDigest";

    @Bean("torgRoleCatalogue")
    @ConditionalOnMissingBean
    RoleCatalogue torgRoleCatalogueWithSources(final TorgSecurityProperties properties,
                                               final ObjectProvider<RoleScopeSource> sources) {
        return roleCatalogue(properties, sources.orderedStream().toList());
    }

    /**
     * @param properties the configuration.
     * @return the role catalogue of the configuration alone, without the sources of closed lists of scopes.
     */
    RoleCatalogue torgRoleCatalogue(final TorgSecurityProperties properties) {
        return roleCatalogue(properties, List.of());
    }

    private static RoleCatalogue roleCatalogue(final TorgSecurityProperties properties,
                                               final Collection<RoleScopeSource> sources) {
        return new RoleCatalogue(properties.getRoles().getFixed(), properties.getRoles().getScoped(),
                closedScopes(properties, sources));
    }

    /**
     * Joins the closed lists of scopes of the configuration and of the sources of the application.
     *
     * @throws IllegalArgumentException if two of them give a list for the same family.
     */
    static Map<String, Collection<String>> closedScopes(final TorgSecurityProperties properties,
                                                        final Collection<RoleScopeSource> sources) {
        Map<String, Collection<String>> result = new LinkedHashMap<>(properties.getRoles().getScopes());
        sources.forEach(source -> source.closedScopes().forEach((family, scopes) -> {
            if (result.putIfAbsent(family, scopes) != null) {
                throw new IllegalArgumentException("Two closed lists of scopes for the family: " + family);
            }
        }));
        return result;
    }

    @Bean
    @ConditionalOnMissingBean
    RoleGroupMapping torgRoleGroupMapping(final RoleCatalogue catalogue, final KpSsoProperties sso) {
        return new RoleGroupMapping(catalogue, sso.getRoleGroupParent());
    }

    @Bean
    @ConditionalOnMissingBean
    RolePolicy torgRolePolicy(final RoleCatalogue catalogue, final TorgSecurityProperties properties) {
        TorgSecurityProperties.RolePolicy policy = properties.getRolePolicy();
        return new RolePolicy(catalogue, policy.getGrants(), policy.getProtectedOwn(),
                properties.getRoles().getAdmin(), policy.getProfileListRoles(), rules(properties));
    }

    /** The extensions of the role policy; all empty by default, which keeps the plain policy of the Torg Codex. */
    static RolePolicy.Rules rules(final TorgSecurityProperties properties) {
        TorgSecurityProperties.RolePolicy policy = properties.getRolePolicy();
        TorgSecurityProperties.History history = properties.getProfile().getHistory();
        Map<String, Set<HistoryVisibility>> manual = new LinkedHashMap<>();
        history.getManualEntries().forEach((role, levels) -> manual.put(role, visibilities(role, levels)));
        return RolePolicy.Rules.builder()
                .selfService(Set.copyOf(policy.getSelfService()))
                .resignable(Set.copyOf(policy.getResignable()))
                .notOnOwn(Set.copyOf(policy.getNotOnOwn()))
                .managerRoles(Set.copyOf(policy.getManagerRoles()))
                .keyViewerRoles(Set.copyOf(policy.getKeyViewerRoles()))
                .restoreRoles(Set.copyOf(policy.getRestoreRoles()))
                .idSearchRoles(Set.copyOf(policy.getIdSearchRoles()))
                .ownerRestores(policy.isOwnerRestores())
                .baseRole(properties.getRoles().getBaseRole())
                .publicProfiles(properties.getVisibility().isPublicProfiles())
                .historyReadAllRoles(Set.copyOf(history.getReadAllRoles()))
                .manualHistory(manual)
                .build();
    }

    private static Set<HistoryVisibility> visibilities(final String role, final Collection<String> levels) {
        return (levels == null ? Set.<String>of() : levels).stream()
                .map(level -> HistoryVisibility.ofSlug(level).orElseThrow(() -> new IllegalArgumentException(
                        "Unknown history visibility of the manual entries of the role " + role + ": " + level)))
                .collect(Collectors.toSet());
    }

    @Bean
    @ConditionalOnMissingBean
    UserProfileEventPublisher torgUserProfileEventPublisher(final ApplicationEventPublisher publisher) {
        // Synchronous Spring application events: the listeners run in the transaction of the use case (ADR-064).
        return publisher::publishEvent;
    }

    @Bean
    @ConditionalOnMissingBean
    ProfileAccess torgProfileAccess(final RolePolicy policy) {
        return new ProfileAccess(policy);
    }

    @Bean
    @ConditionalOnMissingBean
    UserProfilePolicy torgUserProfilePolicy(final TorgSecurityProperties properties) {
        return new UserProfilePolicy(new ProfileExtensions(properties.getProfile().getExtensions().stream()
                .map(TorgSecurityAutoConfiguration::definition).toList()));
    }

    private static ProfileAttributeDefinition definition(final TorgSecurityProperties.Extension extension) {
        return new ProfileAttributeDefinition(extension.getName(), AttributeType.valueOf(upper(extension.getType())),
                extension.getValues(), extension.getReference(), extension.isRequired(), extension.isEncrypted(),
                extension.getMaxLength(), AttributeAccess.valueOf(upper(extension.getVisibility())),
                AttributeAccess.valueOf(upper(extension.getEditableBy())));
    }

    private static String upper(final String value) {
        return value.strip().toUpperCase(Locale.ROOT);
    }

    @Bean
    @ConditionalOnMissingBean
    ApiKeyFormat torgApiKeyFormat(final TorgSecurityProperties properties) {
        return new ApiKeyFormat(properties.getApiKeys().getPrefix());
    }

    @Bean
    @ConditionalOnMissingBean
    ApiKeyLifetime torgApiKeyLifetime(final TorgSecurityProperties properties) {
        TorgSecurityProperties.ApiKeys keys = properties.getApiKeys();
        return new ApiKeyLifetime(keys.getMaxLifetimeStandard(), keys.getMaxLifetimePrivileged(),
                new HashSet<>(keys.getPrivilegedRoles()));
    }

    @Bean
    @ConditionalOnMissingBean
    FieldEncryption torgFieldEncryption(final TorgEncryptionProperties encryption) {
        requireCurrentKey(encryption);
        return new FieldEncryption(encryption.getKeys(), encryption.getCurrentKey(), new SecureRandom());
    }

    @Bean(API_KEY_DIGEST)
    @ConditionalOnMissingBean(name = API_KEY_DIGEST)
    SecretDigest torgApiKeyDigest(final TorgEncryptionProperties encryption, final TorgSecurityProperties properties) {
        String context = properties.getApiKeys().getDigestContext();
        if (context == null || context.isBlank()) {
            throw new IllegalStateException("torg.security.api-keys.digest-context must not be blank.");
        }
        return digest(encryption, context);
    }

    @Bean(DISCORD_ID_DIGEST)
    @ConditionalOnMissingBean(name = DISCORD_ID_DIGEST)
    SecretDigest torgDiscordIdDigest(final TorgEncryptionProperties encryption) {
        return digest(encryption, HmacSecretDigest.DISCORD_ID_CONTEXT);
    }

    @Bean(LINK_CODE_DIGEST)
    @ConditionalOnMissingBean(name = LINK_CODE_DIGEST)
    SecretDigest torgLinkCodeDigest(final TorgEncryptionProperties encryption) {
        return digest(encryption, HmacSecretDigest.LINK_CODE_CONTEXT);
    }

    private static SecretDigest digest(final TorgEncryptionProperties encryption, final String context) {
        requireCurrentKey(encryption);
        return new HmacSecretDigest(encryption.getKeys(), encryption.getCurrentKey(), context);
    }

    /** Fail fast: the shared security function stores credentials, so it never starts without a key. */
    private static void requireCurrentKey(final TorgEncryptionProperties encryption) {
        if (encryption.getCurrentKey() == null || encryption.getCurrentKey().isBlank()) {
            throw new IllegalStateException("torg.security.enabled needs torg.encryption.current-key and its key.");
        }
    }

    @Bean
    @ConditionalOnMissingBean
    ApiKeyRateLimiter torgApiKeyRateLimiter(final ObjectProvider<Clock> clock) {
        return new ApiKeyRateLimiter(clock.getIfAvailable(Clock::systemUTC));
    }
}
