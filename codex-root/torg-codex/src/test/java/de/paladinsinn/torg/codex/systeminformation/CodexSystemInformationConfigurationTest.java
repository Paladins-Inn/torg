/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.systeminformation;

import de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationAuthorResolver;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The caller of the admin pages exists only with the function switched on in a servlet web application. */
class CodexSystemInformationConfigurationTest {
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withUserConfiguration(Properties.class, CodexSystemInformationConfiguration.class);

    @Test
    void theCallerIsConfiguredWithTheAdminAuthority() {
        runner.withPropertyValues("torg.system-information.enabled=true",
                        "torg.system-information.admin-authority=ROLE_CHIEF_EDITOR")
                .run(context -> assertThat(context).hasSingleBean(CodexSystemInformationCallers.class));
    }

    /** With torg-security, the author is the name of the user profile (ADR-059, ADR-064). */
    @Test
    void withProfilesTheAuthorIsTheNameOfTheProfile() {
        UserProfileQuery profiles = mock(UserProfileQuery.class);
        UserProfile profile = UserProfile.newFor(UUID.randomUUID(), new UserProfile.Identity("https://issuer.test",
                "s"), "quinn", "Quinn Q", null, Set.of(), null, Clock.systemUTC());
        when(profiles.findOwn(any())).thenReturn(Optional.of(profile));
        SecurityCallerFactory callers = new SecurityCallerFactory(new RoleCatalogue(List.of("admin"), Map.of()));
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("s").claim("iss", "https://issuer.test")
                .claim("preferred_username", "quinn").build();
        var authentication = new JwtAuthenticationToken(jwt, List.of(), "quinn");

        runner.withPropertyValues("torg.system-information.enabled=true")
                .withBean(UserProfileQuery.class, () -> profiles)
                .withBean(SecurityCallerFactory.class, () -> callers)
                .run(context -> {
                    assertThat(context.getBean(CodexSystemInformationCallers.class).authorName(authentication))
                            .isEqualTo("Quinn Q");
                    assertThat(context.getBean(SystemInformationAuthorResolver.class).authorName(authentication))
                            .isEqualTo("Quinn Q");
                });

        when(profiles.findOwn(any())).thenThrow(new IllegalStateException("database"));
        assertThat(CodexSystemInformationConfiguration.profileName(profiles, callers, authentication)).isEmpty();
    }

    /** Without the translation of the callers the author is the name of the login. */
    @Test
    void withoutTheCallerFactoryTheAuthorIsTheNameOfTheLogin() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("s").claim("preferred_username", "quinn")
                .build();
        var authentication = new JwtAuthenticationToken(jwt, List.of(), "quinn");

        runner.withPropertyValues("torg.system-information.enabled=true")
                .withBean(UserProfileQuery.class, () -> mock(UserProfileQuery.class))
                .run(context -> assertThat(context.getBean(CodexSystemInformationCallers.class)
                        .authorName(authentication)).isEqualTo("quinn"));
    }

    @Test
    void withoutTheFunctionThereIsNoCaller() {
        runner.run(context -> assertThat(context).doesNotHaveBean(CodexSystemInformationCallers.class));
        runner.withPropertyValues("torg.system-information.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(CodexSystemInformationCallers.class));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(TorgSystemInformationProperties.class)
    static class Properties {
    }
}
