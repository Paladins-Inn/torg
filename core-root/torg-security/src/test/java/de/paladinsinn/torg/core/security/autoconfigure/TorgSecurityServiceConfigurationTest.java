/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyQuery;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeLogPort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.application.service.AccountLifecycleService;
import de.paladinsinn.torg.core.security.application.service.ApiKeyService;
import de.paladinsinn.torg.core.security.application.service.DiscordLinkService;
import de.paladinsinn.torg.core.security.application.service.UserProfileService;
import de.paladinsinn.torg.core.security.domain.ApiKeyFormat;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.SecretDigest;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The wiring of the use cases of torg-security with mocked driven ports (ADR-064) and their transactions (ADR-049):
 * the queries run read-only, the commands, logins, the Discord link, and the account lifecycle read-write.
 */
class TorgSecurityServiceConfigurationTest {
    private static final PlatformTransactionManager TRANSACTIONS = mock(PlatformTransactionManager.class);

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(Ports.class, TorgHistoryConfiguration.class,
                    TorgSecurityServiceConfiguration.class);

    @BeforeEach
    void resetTransactions() {
        reset(TRANSACTIONS);
        when(TRANSACTIONS.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
    }

    @Test
    void theUseCasesServeAllTheirPortsBehindTransactionalProxies() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            UserProfileService profiles = context.getBean(UserProfileService.class);
            assertThat(AopUtils.isCglibProxy(profiles)).isTrue();
            assertThat(context.getBean(UserProfileQuery.class)).isSameAs(profiles);
            assertThat(context.getBean(UserProfileCommand.class)).isSameAs(profiles);
            assertThat(context.getBean(UserProfileLogin.class)).isSameAs(profiles);

            ApiKeyService keys = context.getBean(ApiKeyService.class);
            assertThat(AopUtils.isCglibProxy(keys)).isTrue();
            assertThat(context.getBean(ApiKeyQuery.class)).isSameAs(keys);
            assertThat(context.getBean(ApiKeyCommand.class)).isSameAs(keys);
            assertThat(context.getBean(ApiKeyLogin.class)).isSameAs(keys);

            assertThat(AopUtils.isCglibProxy(context.getBean(ProfileHistoryChangeQuery.class))).isTrue();
            assertThat(AopUtils.isCglibProxy(context.getBean(DiscordLink.class))).isTrue();
            assertThat(context.getBean(DiscordLink.class)).isInstanceOf(DiscordLinkService.class);
            assertThat(AopUtils.isCglibProxy(context.getBean(AccountLifecycle.class))).isTrue();
            assertThat(context.getBean(AccountLifecycle.class)).isInstanceOf(AccountLifecycleService.class);
        });
    }

    @Test
    void queriesRunReadOnlyAndCommandsReadWrite() {
        runner.run(context -> {
            assertThat(context.getBean(UserProfileQuery.class).findOwn(SecurityCaller.anonymous())).isEmpty();
            assertThat(lastTransaction().isReadOnly()).isTrue();

            assertThat(context.getBean(ApiKeyQuery.class).lifetime()).isNotNull();
            assertThat(lastTransaction().isReadOnly()).isTrue();

            assertThat(context.getBean(DiscordLink.class).findProfile("no discord id")).isEmpty();
            assertThat(lastTransaction().isReadOnly()).isTrue();

            assertThat(context.getBean(ApiKeyLogin.class).authenticate("no api key")).isEmpty();
            assertThat(lastTransaction().isReadOnly()).isFalse();

            assertThat(context.getBean(AccountLifecycle.class).close(UUID.randomUUID())).isFalse();
            assertThat(lastTransaction().isReadOnly()).isFalse();
            verify(TRANSACTIONS, times(5)).commit(any());
        });
    }

    @Test
    void methodsOfNoPortRunWithoutTransaction() {
        runner.run(context -> {
            assertThat(context.getBean(AccountLifecycle.class).toString()).isNotBlank();

            verify(TRANSACTIONS, never()).getTransaction(any());
        });
    }

    @Test
    void theApplicationReplacesTheUseCases() {
        // An auto-configuration comes after the beans of the application.
        new ApplicationContextRunner()
                .withUserConfiguration(Ports.class, Overrides.class, TorgHistoryConfiguration.class,
                        TorgSecurityServiceConfiguration.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(UserProfileService.class)
                            .doesNotHaveBean(ApiKeyService.class).doesNotHaveBean(DiscordLinkService.class)
                            .doesNotHaveBean(AccountLifecycleService.class);
                    assertThat(context).hasSingleBean(UserProfileQuery.class).hasSingleBean(ApiKeyQuery.class)
                            .hasSingleBean(DiscordLink.class).hasSingleBean(AccountLifecycle.class);
                });
    }

    @Test
    void theAutoConfigurationIsOffByDefault() {
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(TorgSecurityAutoConfiguration.class))
                .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(UserProfileService.class)
                        .doesNotHaveBean(TorgSecurityServiceConfiguration.class));
    }

    @Test
    void theClockOfTheApplicationIsUsed() {
        Clock fixed = Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC);
        runner.withBean(Clock.class, () -> fixed).withBean(ProfileExtension.class, () -> mock(ProfileExtension.class))
                .run(context -> assertThat(context).hasNotFailed().hasSingleBean(UserProfileService.class));
    }

    private static TransactionDefinition lastTransaction() {
        ArgumentCaptor<TransactionDefinition> definition = ArgumentCaptor.forClass(TransactionDefinition.class);
        verify(TRANSACTIONS, atLeastOnce()).getTransaction(definition.capture());
        List<TransactionDefinition> all = definition.getAllValues();
        return all.getLast();
    }

    /** The driven ports, policies, and digests that the auto-configuration and the persistence provide. */
    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(TorgSecurityProperties.class)
    static class Ports {
        @Bean
        PlatformTransactionManager transactionManager() {
            return TRANSACTIONS;
        }

        @Bean
        UserProfilePersistencePort profilePersistence() {
            UserProfilePersistencePort port = mock(UserProfilePersistencePort.class);
            when(port.findById(any())).thenReturn(Optional.empty());
            return port;
        }

        @Bean
        ProfileHistoryPersistencePort historyPersistence() {
            return mock(ProfileHistoryPersistencePort.class);
        }

        @Bean
        ProfileChangeLogPort changeLog() {
            return mock(ProfileChangeLogPort.class);
        }

        @Bean
        ApiKeyPersistencePort keyPersistence() {
            return mock(ApiKeyPersistencePort.class);
        }

        @Bean
        LinkCodePersistencePort codePersistence() {
            return mock(LinkCodePersistencePort.class);
        }

        @Bean
        IdentityProviderRolePort identityProvider() {
            return mock(IdentityProviderRolePort.class);
        }

        @Bean
        UserProfilePolicy profilePolicy() {
            return new UserProfilePolicy(ProfileExtensions.NONE);
        }

        @Bean
        ProfileAccess access() {
            return new ProfileAccess(Fixtures.policy());
        }

        @Bean
        ApiKeyFormat format() {
            return new ApiKeyFormat("torg_");
        }

        @Bean
        ApiKeyLifetime lifetime() {
            return new ApiKeyLifetime(Period.ofYears(2), Period.ofMonths(3), Set.of(Fixtures.ADMIN));
        }

        @Bean(TorgSecurityAutoConfiguration.API_KEY_DIGEST)
        SecretDigest apiKeyDigest() {
            return mock(SecretDigest.class);
        }

        @Bean(TorgSecurityAutoConfiguration.DISCORD_ID_DIGEST)
        SecretDigest discordIdDigest() {
            return mock(SecretDigest.class);
        }

        @Bean(TorgSecurityAutoConfiguration.LINK_CODE_DIGEST)
        SecretDigest linkCodeDigest() {
            return mock(SecretDigest.class);
        }
    }

    /** Use cases of the application. */
    @Configuration(proxyBeanMethods = false)
    static class Overrides {
        @Bean
        UserProfileQuery ownProfiles() {
            return mock(UserProfileQuery.class);
        }

        @Bean
        ApiKeyQuery ownKeys() {
            return mock(ApiKeyQuery.class);
        }

        @Bean
        DiscordLink ownLink() {
            return mock(DiscordLink.class);
        }

        @Bean
        AccountLifecycle ownLifecycle() {
            return mock(AccountLifecycle.class);
        }
    }
}
