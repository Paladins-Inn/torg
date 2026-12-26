/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.api.UserProfileApiController;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyQuery;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.application.service.AccountLifecycleService;
import de.paladinsinn.torg.core.security.application.service.ApiKeyService;
import de.paladinsinn.torg.core.security.application.service.DiscordLinkService;
import de.paladinsinn.torg.core.security.application.service.UserProfileService;
import de.paladinsinn.torg.core.security.keycloak.UnconfiguredRoleAdapter;
import de.paladinsinn.torg.core.security.persistence.JpaApiKeyPersistenceAdapter;
import de.paladinsinn.torg.core.security.persistence.JpaLinkCodePersistenceAdapter;
import de.paladinsinn.torg.core.security.persistence.JpaProfileHistoryPersistenceAdapter;
import de.paladinsinn.torg.core.security.persistence.JpaUserProfilePersistenceAdapter;
import de.paladinsinn.torg.core.security.persistence.SecurityPersistenceTestSupport;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.BearerTokenProfileResolver;
import de.paladinsinn.torg.core.security.security.RoleGroupJwtAuthenticationConverter;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import de.paladinsinn.torg.core.security.web.UserProfileApiKeyPagesController;
import de.paladinsinn.torg.core.security.web.UserProfilePagesController;
import de.paladinsinn.torg.core.securitytest.SecurityPersistenceTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The FULL auto-configuration of torg-security against PostgreSQL (ADR-064): with {@code torg.security.enabled}, an
 * encryption key, the role catalogue, and the pages and the API switched on, but without SSO client (the unconfigured
 * Keycloak adapter), the context starts with the persistence adapters, the use cases behind their in-ports, the Spring
 * Security building blocks, and the web and API controllers. The use cases run in real transactions (ADR-049).
 */
@SpringBootTest(classes = {SecurityPersistenceTestApplication.class, SecurityPersistenceTestSupport.Containers.class},
        properties = {
            "spring.liquibase.change-log=classpath:db/changelog/security-persistence-test/master.yaml",
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.open-in-view=false",
            "torg.security.enabled=true",
            "torg.security.roles.fixed=admin,chief-editor",
            "torg.security.roles.scoped.editors=ROLE_EDITOR_",
            "torg.security.web.enabled=true",
            "torg.security.api.enabled=true",
            "torg.encryption.current-key=test",
            "torg.encryption.keys.test=AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=",
            "kp.sso.role-group-parent=torg-test"
        })
class TorgSecurityAutoConfigurationIT {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    @Autowired
    private ApplicationContext context;

    @Test
    void thePersistenceAdaptersAreRegistered() {
        assertThat(context.getBean(UserProfilePersistencePort.class)).isInstanceOf(
                JpaUserProfilePersistenceAdapter.class);
        assertThat(context.getBean(ApiKeyPersistencePort.class)).isInstanceOf(JpaApiKeyPersistenceAdapter.class);
        assertThat(context.getBean(LinkCodePersistencePort.class)).isInstanceOf(JpaLinkCodePersistenceAdapter.class);
        assertThat(context.getBean(ProfileHistoryPersistencePort.class))
                .isInstanceOf(JpaProfileHistoryPersistenceAdapter.class);
    }

    @Test
    void theUseCasesServeTheirInPortsBehindTransactionalProxies() {
        UserProfileService profiles = context.getBean(UserProfileService.class);
        assertThat(AopUtils.isAopProxy(profiles)).isTrue();
        assertThat(context.getBean(UserProfileQuery.class)).isSameAs(profiles);
        assertThat(context.getBean(UserProfileCommand.class)).isSameAs(profiles);
        assertThat(context.getBean(UserProfileLogin.class)).isSameAs(profiles);
        ApiKeyService keys = context.getBean(ApiKeyService.class);
        assertThat(context.getBean(ApiKeyQuery.class)).isSameAs(keys);
        assertThat(context.getBean(ApiKeyCommand.class)).isSameAs(keys);
        assertThat(context.getBean(ApiKeyLogin.class)).isSameAs(keys);
        assertThat(context.getBean(DiscordLink.class)).isInstanceOf(DiscordLinkService.class);
        assertThat(context.getBean(AccountLifecycle.class)).isInstanceOf(AccountLifecycleService.class);
    }

    @Test
    void theSecurityBeansUseTheUnconfiguredKeycloakAdapter() {
        assertThat(context.getBean(IdentityProviderRolePort.class)).isInstanceOf(UnconfiguredRoleAdapter.class);
        assertThat(context.getBeansOfType(SecurityCallerFactory.class)).hasSize(1);
        assertThat(context.getBeansOfType(ApiKeyAuthenticationFilterFactory.class)).hasSize(1);
        assertThat(context.getBeansOfType(UserProfileLoginAuthoritiesMapper.class)).hasSize(1);
        assertThat(context.getBeansOfType(BearerTokenProfileResolver.class)).hasSize(1);
        assertThat(context.getBeansOfType(RoleGroupJwtAuthenticationConverter.class)).hasSize(1);
    }

    @Test
    void thePagesAndTheApiAreRegistered() {
        assertThat(context.getBeansOfType(UserProfilePagesController.class)).hasSize(1);
        assertThat(context.getBeansOfType(UserProfileApiKeyPagesController.class)).hasSize(1);
        assertThat(context.getBeansOfType(UserProfileApiController.class)).hasSize(1);
    }

    @Test
    void theUseCasesRunInRealTransactions() {
        SecurityCaller unknown = new SecurityCaller(UUID.randomUUID(), ISSUER, "sub-nobody", Set.of());

        assertThat(context.getBean(UserProfileQuery.class).findOwn(unknown)).isEmpty();
        assertThat(context.getBean(AccountLifecycle.class).close(UUID.randomUUID())).isFalse();
        assertThat(context.getBean(AccountLifecycle.class).purge()).isNotNegative();
    }
}
