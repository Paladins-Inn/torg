/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import io.micrometer.observation.ObservationRegistry;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static de.paladinsinn.security.SecurityTestFixtures.CORE;
import static de.paladinsinn.security.SecurityTestFixtures.CUSTOMER_ID;
import static de.paladinsinn.security.SecurityTestFixtures.names;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Slice test for {@link DriveThruSecurityConfig} imported via {@link EnableDrivethruRPGSecurity}: the default
 * stateless chain lets health probes through, rejects anonymous visitors on protected paths, and admits
 * requests carrying a valid {@code Authorization: ApiKey} header with their {@code ROLE_<codex-id>} authorities.
 */
@SpringJUnitWebConfig(DriveThruSecurityConfigTest.Beans.class)
class DriveThruSecurityConfigTest {

    private static final String API_KEY = "secret-api-key";
    private static final int PRODUCT_ID = 101;
    private static final int NOT_FOUND = 404;
    private static final int UNAUTHORIZED = 401;
    private static final int FORBIDDEN = 403;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private List<SecurityFilterChain> chains;

    @Autowired
    private DriveThruRPGService driveThruRPGService;

    @Autowired
    private CatalogReferenceQuery catalogReferenceQuery;

    @Autowired
    private DriveThruUserService driveThruUserService;

    private final AtomicReference<Authentication> admitted = new AtomicReference<>();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        reset(driveThruRPGService, catalogReferenceQuery);
        admitted.set(null);
        Filter captureAdmitted = (request, response, chain) -> {
            admitted.set(SecurityContextHolder.getContext().getAuthentication());
            chain.doFilter(request, response);
        };
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .addFilters(captureAdmitted)
                .build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void wiresSingleChainBackedByDriveThruProvider() {
        assertThat(chains).hasSize(1);
        assertThat(authenticationManager).isInstanceOfSatisfying(ProviderManager.class, manager ->
                assertThat(manager.getProviders()).singleElement().isInstanceOf(DriveThruAuthenticationProvider.class));
        assertThat(driveThruUserService.getCurrentUser()).isEmpty();
    }

    @Test
    void healthProbesArePublic() throws Exception {
        mockMvc.perform(get("/actuator/health/liveness")).andExpect(status().is(NOT_FOUND));

        assertThat(names(admitted.get().getAuthorities())).containsExactly("ROLE_core-rulebook");
    }

    @Test
    void anonymousVisitorsAreRejectedOnProtectedPaths() throws Exception {
        MvcResult result = mockMvc.perform(get("/codex/publications")).andExpect(status().is(FORBIDDEN)).andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
        assertThat(admitted.get()).isNull();
    }

    @Test
    void validApiKeyHeaderPassesWithOwnershipAuthoritiesAndNoSession() throws Exception {
        DrivethruToken token = new DrivethruToken();
        token.setCustomerId(CUSTOMER_ID);
        when(driveThruRPGService.getToken(API_KEY)).thenReturn(token);
        when(driveThruRPGService.getIdsOfOwnedProducts(any())).thenReturn(List.of(PRODUCT_ID));
        when(catalogReferenceQuery.findPublicationsByProductIds(Set.of(PRODUCT_ID)))
                .thenReturn(List.of(new CatalogPublicationReference(UUID.randomUUID(), "Core", CORE)));

        MvcResult result = mockMvc.perform(get("/codex/publications")
                        .header(HttpHeaders.AUTHORIZATION, ApiKeyAuthenticationFilter.API_KEY_PREFIX + API_KEY))
                .andExpect(status().is(NOT_FOUND))
                .andReturn();

        assertThat(admitted.get()).isInstanceOf(ApiKeyAuthenticationToken.class);
        assertThat(names(admitted.get().getAuthorities())).containsExactly("ROLE_DRIVETHRU_USER", "ROLE_core-rulebook");
        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void invalidApiKeyHeaderIsUnauthorized() throws Exception {
        when(driveThruRPGService.getToken(API_KEY)).thenThrow(new NoValidTokenException());

        mockMvc.perform(get("/codex/publications")
                        .header(HttpHeaders.AUTHORIZATION, ApiKeyAuthenticationFilter.API_KEY_PREFIX + API_KEY))
                .andExpect(status().is(UNAUTHORIZED));

        assertThat(admitted.get()).isNull();
    }

    /**
     * Minimal collaborators for the imported DriveThruRPG security configuration.
     */
    @Configuration
    @EnableDrivethruRPGSecurity
    static class Beans {

        @Bean
        DriveThruRPGService driveThruRPGService() {
            return mock(DriveThruRPGService.class);
        }

        @Bean
        CatalogReferenceQuery catalogReferenceQuery() {
            return mock(CatalogReferenceQuery.class);
        }

        @Bean
        ObservationRegistry observationRegistry() {
            return ObservationRegistry.NOOP;
        }

        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager();
        }
    }
}
