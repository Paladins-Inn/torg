/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilter;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.ProfileSessionState;
import de.paladinsinn.torg.core.security.security.ProfileSessionStateFilter;
import de.paladinsinn.torg.core.security.security.RoleGroupJwtAuthenticationConverter;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import de.paladinsinn.torg.codex.web.codex.CodexAuthController;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.env.MockPropertySource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The check of the profile state of web sessions (ADR-064) is in the chains that hold OIDC sessions, in front of the
 * authorization, and only if {@code torg.security.session-state} switches it on and provides the check: the reader chain
 * of {@link TorgCodexSecurityConfig} and the browser chain of the admin surfaces of {@link CodexAdminSecurityConfig}.
 */
class ProfileSessionStateChainTest {

    @Test
    void theReaderChainChecksTheProfileStateBeforeTheAuthorization() {
        try (AnnotationConfigWebApplicationContext context = context(true, false)) {
            List<Filter> filters = chain(context, new MockHttpServletRequest("GET", "/spells")).getFilters();

            assertThat(filters).hasAtLeastOneElementOfType(CsrfFilter.class);
            assertThat(indexOf(filters, ProfileSessionStateFilter.class))
                    .isLessThan(indexOf(filters, AuthorizationFilter.class));
        }
    }

    @Test
    void theReaderChainHasNoCheckWithoutTheBean() {
        try (AnnotationConfigWebApplicationContext context = context(false, false)) {
            List<Filter> filters = chain(context, new MockHttpServletRequest("GET", "/spells")).getFilters();

            assertThat(filters).hasAtLeastOneElementOfType(CsrfFilter.class)
                    .doesNotHaveAnyElementsOfTypes(ProfileSessionStateFilter.class);
        }
    }

    @Test
    void theApiChainsStayStateless() {
        try (AnnotationConfigWebApplicationContext context = context(true, true)) {
            assertThat(chain(context, new MockHttpServletRequest("GET", "/api/spells")).getFilters())
                    .doesNotHaveAnyElementsOfTypes(ProfileSessionStateFilter.class);
            assertThat(chain(context, new MockHttpServletRequest("GET", "/api/admin/spells")).getFilters())
                    .doesNotHaveAnyElementsOfTypes(ProfileSessionStateFilter.class);
        }
    }

    @Test
    void theAdminBrowserChainChecksTheProfileStateBeforeTheOtherChecksOfTheAuthorization() {
        try (AnnotationConfigWebApplicationContext context = context(true, true)) {
            List<Filter> filters = chain(context, new MockHttpServletRequest("GET", "/admin/catalog")).getFilters();

            int state = indexOf(filters, ProfileSessionStateFilter.class);
            assertThat(state).isLessThan(indexOf(filters, AuthorizationFilter.class));
            assertThat(state).isLessThan(indexOf(filters,
                    CodexAdminSecurityConfig.ActiveProfileFilter.class));
        }
    }

    @Test
    void theAdminBrowserChainHasNoCheckWithoutTheBean() {
        try (AnnotationConfigWebApplicationContext context = context(false, true)) {
            assertThat(chain(context, new MockHttpServletRequest("GET", "/admin/catalog")).getFilters())
                    .hasAtLeastOneElementOfType(CodexAdminSecurityConfig.ActiveProfileFilter.class)
                    .doesNotHaveAnyElementsOfTypes(ProfileSessionStateFilter.class);
        }
    }

    private static AnnotationConfigWebApplicationContext context(final boolean withState, final boolean sso) {
        AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MockPropertySource().withProperty(
                "torg.security.enabled", String.valueOf(sso)).withProperty(
                "spring.security.oauth2.resourceserver.jwt.audiences", "torg-codex"));
        context.register(BaseConfiguration.class);
        if (withState) {
            context.addBeanFactoryPostProcessor(bf -> bf.registerSingleton("state", mock(ProfileSessionState.class)));
        }
        context.refresh();
        return context;
    }

    private static SecurityFilterChain chain(final AnnotationConfigWebApplicationContext context,
                                             final MockHttpServletRequest request) {
        FilterChainProxy proxy = context.getBean(FilterChainProxy.class);
        return proxy.getFilterChains().stream().filter(candidate -> candidate.matches(request)).findFirst()
                .orElseThrow();
    }

    private static int indexOf(final List<Filter> filters, final Class<? extends Filter> type) {
        for (int i = 0; i < filters.size(); i++) {
            if (type.isInstance(filters.get(i))) {
                return i;
            }
        }
        throw new AssertionError(type.getSimpleName() + " not in chain");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({TorgCodexSecurityConfig.class, CodexAuthController.class})
    static class BaseConfiguration {
        @Bean
        AuthenticationManager authenticationManager() {
            return mock(AuthenticationManager.class);
        }

        @Bean
        CodexViewMapper viewMapper() {
            return mock(CodexViewMapper.class);
        }

        @Bean
        UserProfileQuery userProfileQuery() {
            return mock(UserProfileQuery.class);
        }

        @Bean
        SecurityCallerFactory securityCallerFactory() {
            return new SecurityCallerFactory(new RoleCatalogue(List.of("admin"), Map.of()));
        }

        @Bean
        UserProfileLoginAuthoritiesMapper profileLogin() {
            return mock(UserProfileLoginAuthoritiesMapper.class);
        }

        @Bean
        ApiKeyAuthenticationFilterFactory apiKeys() {
            ApiKeyAuthenticationFilterFactory apiKeys = mock(ApiKeyAuthenticationFilterFactory.class);
            org.mockito.Mockito.when(apiKeys.create()).thenAnswer(call -> mock(ApiKeyAuthenticationFilter.class));
            return apiKeys;
        }

        @Bean
        RoleGroupJwtAuthenticationConverter bearerConverter() {
            return mock(RoleGroupJwtAuthenticationConverter.class);
        }

        @Bean
        JwtDecoder jwtDecoder() {
            return mock(JwtDecoder.class);
        }

        @Bean
        ClientRegistrationRepository clientRegistrations() {
            return new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId("sso")
                    .clientId("browser").authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri("{baseUrl}/admin/login/oauth2/code/sso")
                    .authorizationUri("https://idp.example.org/auth").tokenUri("https://idp.example.org/token")
                    .build());
        }
    }
}
