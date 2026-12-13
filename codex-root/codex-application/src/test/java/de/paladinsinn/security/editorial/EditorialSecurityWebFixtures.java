/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort.UnavailableException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.endpoint.OAuth2AccessTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoderFactory;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.io.IOException;

import static org.mockito.Mockito.mock;

/**
 * Minimal servlet web contexts that build both editorial filter chains through {@link EditorialSecurityConfig}
 * with a mocked {@link KeycloakEditorialPermissions} and mocked OAuth2 token/ID-token handling, so no request ever
 * leaves the JVM.
 */
final class EditorialSecurityWebFixtures {
    /** Request header that makes {@link Endpoints} fail in a chosen way after the filters passed. */
    static final String FAIL = "X-Editorial-Fail";

    private EditorialSecurityWebFixtures() {
    }

    static AnnotationConfigWebApplicationContext start(Class<?> identityProvider) {
        var context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Web.class, identityProvider);
        context.refresh();
        return context;
    }

    /** Both editorial chains as the production configuration declares them. */
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    static class Web {
        @Bean
        Endpoints endpoints() {
            return new Endpoints();
        }

        @Bean
        KeycloakEditorialPermissions permissions() {
            return mock(KeycloakEditorialPermissions.class);
        }

        @Bean
        CorsConfigurationSource uiCorsConfigurationSource() {
            return new UrlBasedCorsConfigurationSource();
        }

        @Bean
        SecurityFilterChain api(HttpSecurity http, EditorialSecurityConfig config, KeycloakEditorialPermissions p) {
            return config.editorialApi(http, p);
        }

        @Bean
        SecurityFilterChain browser(HttpSecurity http, EditorialSecurityConfig config, KeycloakEditorialPermissions p,
                                    CorsConfigurationSource uiCorsConfigurationSource) {
            return config.editorialBrowser(http, p, uiCorsConfigurationSource);
        }
    }

    /** A complete, consistent editorial identity-provider configuration. */
    @Configuration(proxyBeanMethods = false)
    static class ConfiguredIdentityProvider {
        @Bean
        JwtDecoder accessDecoder() {
            return mock(JwtDecoder.class);
        }

        @Bean
        EditorialSecurityConfig editorialSecurityConfig(JwtDecoder accessDecoder) {
            return new EditorialSecurityConfig(EditorialSecurityFixtures.provider(accessDecoder));
        }

        @Bean
        @SuppressWarnings("unchecked")
        JwtDecoderFactory<ClientRegistration> idTokenDecoders() {
            return mock(JwtDecoderFactory.class);
        }

        @Bean
        @SuppressWarnings("unchecked")
        OAuth2AccessTokenResponseClient<OAuth2AuthorizationCodeGrantRequest> tokenResponses() {
            return mock(OAuth2AccessTokenResponseClient.class);
        }
    }

    /** No editorial identity provider: both chains must deny everything. */
    @Configuration(proxyBeanMethods = false)
    static class MissingIdentityProvider {
        @Bean
        EditorialSecurityConfig editorialSecurityConfig() {
            return new EditorialSecurityConfig(new EditorialProvider(null, null,
                    EditorialSecurityFixtures.jwtProperties(), null));
        }
    }

    /** Stand-in for the admin UI and API controllers behind the chains. */
    @RestController
    static class Endpoints {
        @RequestMapping({"/api/admin/**", "/admin/**"})
        String handle(HttpServletRequest request, HttpServletResponse response) throws IOException {
            String fail = request.getHeader(FAIL);
            if ("unavailable".equals(fail)) {
                throw new UnavailableException();
            }
            if ("committed".equals(fail)) {
                response.getWriter().write("partial");
                response.flushBuffer();
                throw new UnavailableException();
            }
            if ("denied".equals(fail)) {
                throw new AccessDeniedException("method security");
            }
            if ("broken".equals(fail)) {
                throw new IllegalStateException("broken");
            }
            return "ok";
        }
    }
}
