/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyQuery;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeExtension;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeLogPort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfileEventPublisher;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePurgeHook;
import de.paladinsinn.torg.core.security.application.service.AccountLifecycleService;
import de.paladinsinn.torg.core.security.application.service.ApiKeyService;
import de.paladinsinn.torg.core.security.application.service.DiscordLinkService;
import de.paladinsinn.torg.core.security.application.service.ProfileHistoryChangeService;
import de.paladinsinn.torg.core.security.application.service.UserProfileService;
import de.paladinsinn.torg.core.security.domain.ApiKeyFormat;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;
import de.paladinsinn.torg.core.security.domain.SecretDigest;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.persistence.history.HistoryBoundary;
import de.paladinsinn.torg.core.persistence.history.HistoryWriter;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Wires the use cases of the shared security function (ADR-064), imported by {@link TorgSecurityAutoConfiguration}.
 * Each use case is one bean that serves all its driving ports, so the web, API, and Spring Security beans find it by
 * its port. An application replaces a use case by its own bean of the ports.
 *
 * <p>Each use case runs behind a transactional proxy (ADR-049): the methods of the read-write ports run in a read-write
 * transaction on the primary database, and the methods of the read-only ports ({@link UserProfileQuery},
 * {@link ApiKeyQuery}, and {@link DiscordLink#findProfile(String)}) in a read-only transaction, which the lazy
 * connection proxy of torg-persistence sends to the read-only database. The use-case classes stay free of framework
 * annotations (ADR-005). {@link HistoryBoundary} surrounds the transaction and writes the history of the profiles after it
 * (ADR-053). The clock is the {@link Clock} bean of the application, otherwise UTC.
 */
@Configuration(proxyBeanMethods = false)
public class TorgSecurityServiceConfiguration {
    /** The driving ports of torg-security: {@code true} for a read-only port. */
    static final Map<Class<?>, Boolean> PORTS = Map.of(
            UserProfileQuery.class, true,
            ProfileHistoryChangeQuery.class, true,
            UserProfileCommand.class, false,
            UserProfileLogin.class, false,
            ApiKeyQuery.class, true,
            ApiKeyCommand.class, false,
            ApiKeyLogin.class, false,
            DiscordLink.class, false,
            AccountLifecycle.class, false);
    /** The read-only methods of the read-write ports. */
    static final Map<Class<?>, Set<String>> READ_ONLY_METHODS = Map.of(DiscordLink.class,
            Set.of("findProfile", "discordIdOf"));

    @Bean
    @ConditionalOnMissingBean({UserProfileQuery.class, UserProfileCommand.class, UserProfileLogin.class})
    @SuppressWarnings("java:S107") // the use case of the profiles takes its ports, policies, and the clock
    UserProfileService torgUserProfileService(
            final UserProfilePersistencePort persistence, final ProfileHistoryPersistencePort history,
            final IdentityProviderRolePort identityProvider, final UserProfilePolicy policy,
            final ProfileAccess access, final ObjectProvider<ProfileExtension> extensions,
            final ObjectProvider<Clock> clock, final ObjectProvider<UserProfileEventPublisher> events,
            final HistoryWriter historyWriter, final BeanFactory beanFactory) {
        return transactional(new UserProfileService(persistence, history, identityProvider, policy, access,
                extensions.orderedStream().toList(), clock(clock), ids(), events(events)), historyWriter, beanFactory);
    }

    @Bean
    @ConditionalOnMissingBean(ProfileHistoryChangeQuery.class)
    @SuppressWarnings("java:S107") // the use case takes its ports and policies
    ProfileHistoryChangeService torgProfileHistoryChangeService(
            final UserProfilePersistencePort profiles, final ProfileHistoryPersistencePort history,
            final ProfileChangeLogPort changeLog, final ProfileAccess access,
            final ObjectProvider<ProfileChangeExtension> extensions, final HistoryWriter historyWriter,
            final BeanFactory beanFactory) {
        return transactional(new ProfileHistoryChangeService(profiles, history, changeLog, access,
                extensions.orderedStream().toList()), historyWriter, beanFactory);
    }

    @Bean
    @ConditionalOnMissingBean({ApiKeyQuery.class, ApiKeyCommand.class, ApiKeyLogin.class})
    @SuppressWarnings("java:S107") // the use case of the API keys takes its ports, policies, and the clock
    ApiKeyService torgApiKeyService(
            final ApiKeyPersistencePort persistence, final UserProfilePersistencePort profiles,
            final IdentityProviderRolePort identityProvider, final ProfileAccess access, final ApiKeyFormat format,
            @Qualifier(TorgSecurityAutoConfiguration.API_KEY_DIGEST) final SecretDigest digest,
            final ApiKeyLifetime lifetime, final TorgSecurityProperties properties,
            final ObjectProvider<Clock> clock, final ObjectProvider<UserProfileEventPublisher> events,
            final HistoryWriter historyWriter, final BeanFactory beanFactory) {
        return transactional(ApiKeyService.builder()
                .persistence(persistence).profiles(profiles).identityProvider(identityProvider).access(access)
                .format(format).digest(digest).lifetime(lifetime)
                .roleCheckInterval(properties.getApiKeys().getRoleCheckInterval())
                .random(new SecureRandom()).clock(clock(clock)).ids(ids()).events(events(events))
                .build(), historyWriter, beanFactory);
    }

    @Bean
    @ConditionalOnMissingBean(DiscordLink.class)
    @SuppressWarnings("java:S107") // the use case of the Discord link takes its ports, digests, and the clock
    DiscordLinkService torgDiscordLinkService(
            final UserProfilePersistencePort profiles, final LinkCodePersistencePort codes,
            final ProfileAccess access,
            @Qualifier(TorgSecurityAutoConfiguration.LINK_CODE_DIGEST) final SecretDigest codeDigest,
            @Qualifier(TorgSecurityAutoConfiguration.DISCORD_ID_DIGEST) final SecretDigest discordIdDigest,
            final TorgSecurityProperties properties, final ObjectProvider<Clock> clock,
            final ObjectProvider<UserProfileEventPublisher> events, final HistoryWriter historyWriter,
            final BeanFactory beanFactory) {
        return transactional(DiscordLinkService.builder()
                .profiles(profiles).codes(codes).access(access).codeDigest(codeDigest)
                .discordIdDigest(discordIdDigest)
                .linkCodeLifetime(properties.getProfile().getLinkCodeLifetime())
                .random(new SecureRandom()).clock(clock(clock)).events(events(events))
                .build(), historyWriter, beanFactory);
    }

    @Bean
    @ConditionalOnMissingBean(AccountLifecycle.class)
    AccountLifecycleService torgAccountLifecycleService(
            final UserProfilePersistencePort profiles, final LinkCodePersistencePort codes,
            final ProfileAccess access, final TorgSecurityProperties properties,
            final ObjectProvider<Clock> clock, final ObjectProvider<UserProfileEventPublisher> events,
            final ObjectProvider<UserProfilePurgeHook> purgeHooks, final HistoryWriter historyWriter,
            final BeanFactory beanFactory) {
        // The purge hooks of the application run before each profile is deleted, in their order (ADR-064).
        return transactional(new AccountLifecycleService(profiles, codes, access,
                properties.getProfile().getRetention(), clock(clock), events(events),
                purgeHooks.orderedStream().toList()), historyWriter, beanFactory);
    }

    private static Clock clock(final ObjectProvider<Clock> clock) {
        return clock.getIfAvailable(Clock::systemUTC);
    }

    /** The publisher of the auto-configuration, or none if an application wires the use cases without it. */
    private static UserProfileEventPublisher events(final ObjectProvider<UserProfileEventPublisher> events) {
        return events.getIfAvailable(() -> UserProfileEventPublisher.NONE);
    }

    private static Supplier<UUID> ids() {
        return UUID::randomUUID;
    }

    /**
     * @param service     the use case.
     * @param writer      writes the history of the use case after its transaction (ADR-053).
     * @param beanFactory the bean factory, where the interceptor finds the transaction manager when the first use
     *                    case runs.
     * @param <T>         the class of the use case.
     * @return a class-based proxy of the use case that runs the methods of its driving ports in transactions.
     */
    static <T> T transactional(final T service, final HistoryWriter writer, final BeanFactory beanFactory) {
        PortTransactionAttributeSource source = new PortTransactionAttributeSource(PORTS, READ_ONLY_METHODS);
        TransactionInterceptor interceptor = new TransactionInterceptor();
        interceptor.setTransactionAttributeSource(source);
        interceptor.setBeanFactory(beanFactory);
        ProxyFactory factory = new ProxyFactory(service);
        factory.setProxyTargetClass(true);
        // The first advice is the outermost one: the history follows the end of the transaction.
        factory.addAdvice(new HistoryBoundary(() -> writer));
        factory.addAdvice(interceptor);
        @SuppressWarnings("unchecked")
        T proxy = (T) factory.getProxy(service.getClass().getClassLoader());
        return proxy;
    }
}
