/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.security.ApiKeyAuthenticationFilter;
import de.paladinsinn.security.DriveThruLibrarySynchronizer;
import de.paladinsinn.security.LibrarySyncMergeFilter;
import de.paladinsinn.security.LibrarySyncProperties;
import de.paladinsinn.security.LibrarySyncRegistry;
import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationResources;
import de.paladinsinn.torg.codex.web.codex.CodexAuthController;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import jakarta.servlet.Filter;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The reader chain of {@link TorgCodexSecurityConfig} contains the {@link LibrarySyncMergeFilter} directly after the
 * {@link SecurityContextHolderFilter} when the distributed library sync beans are present, and omits it when one of
 * them is missing (ADR-023). Without the sync beans the chain behaves as before.
 * The stateless chain of the reader REST API has neither the merge filter nor CSRF protection.
 */
class TorgCodexSecurityConfigSyncFilterTest {

    /** The sync beans of the application context; each missing bean must keep the filter out of the chain. */
    private enum Missing { NONE, SYNCHRONIZER, REGISTRY, PROPERTIES }

    @Test
    void readerChainHasMergeFilterRightAfterSecurityContextHolderFilterWhenAllSyncBeansExist() {
        try (AnnotationConfigWebApplicationContext context = contextWithout(Missing.NONE)) {
            List<Filter> filters = readerChainFilters(context);

            assertThat(filters).hasAtLeastOneElementOfType(LibrarySyncMergeFilter.class);
            int holder = indexOf(filters, SecurityContextHolderFilter.class);
            assertThat(filters.get(holder + 1)).isInstanceOf(LibrarySyncMergeFilter.class);
        }
    }

    @ParameterizedTest
    @EnumSource(value = Missing.class, names = "NONE", mode = EnumSource.Mode.EXCLUDE)
    void readerChainOmitsMergeFilterWhenOneSyncBeanIsMissing(final Missing missing) {
        try (AnnotationConfigWebApplicationContext context = contextWithout(missing)) {
            List<Filter> filters = readerChainFilters(context);

            assertThat(filters).doesNotHaveAnyElementsOfTypes(LibrarySyncMergeFilter.class);
            assertThat(filters).hasAtLeastOneElementOfType(SecurityContextHolderFilter.class);
        }
    }

    private static AnnotationConfigWebApplicationContext contextWithout(final Missing missing) {
        AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(BaseConfiguration.class);
        if (missing != Missing.SYNCHRONIZER) {
            context.addBeanFactoryPostProcessor(bf -> bf.registerSingleton("synchronizer", mock(DriveThruLibrarySynchronizer.class)));
        }
        if (missing != Missing.REGISTRY) {
            context.addBeanFactoryPostProcessor(bf -> bf.registerSingleton("registry",
                    new LibrarySyncRegistry(Duration.ofMinutes(5), Clock.systemUTC())));
        }
        if (missing != Missing.PROPERTIES) {
            context.addBeanFactoryPostProcessor(bf -> bf.registerSingleton("properties", LibrarySyncProperties.defaults()));
        }
        context.refresh();
        return context;
    }

    private static List<Filter> readerChainFilters(final AnnotationConfigWebApplicationContext context) {
        FilterChainProxy proxy = context.getBean(FilterChainProxy.class);
        for (SecurityFilterChain chain : proxy.getFilterChains()) {
            List<Filter> filters = chain.getFilters();
            if (filters.stream().anyMatch(ApiKeyAuthenticationFilter.class::isInstance)
                    && filters.stream().anyMatch(CsrfFilter.class::isInstance)) {
                return filters;
            }
        }
        throw new AssertionError("Reader security chain (with the API key and CSRF filters) not found");
    }

    @Test
    void apiChainIsStatelessWithoutCsrfAndWithoutMergeFilter() {
        try (AnnotationConfigWebApplicationContext context = contextWithout(Missing.NONE)) {
            SecurityFilterChain api = context.getBean(FilterChainProxy.class).getFilterChains().stream()
                    .filter(chain -> chain.matches(new MockHttpServletRequest("GET", "/api/spells")))
                    .findFirst().orElseThrow();

            assertThat(api.getFilters()).hasAtLeastOneElementOfType(ApiKeyAuthenticationFilter.class)
                    .doesNotHaveAnyElementsOfTypes(CsrfFilter.class, LibrarySyncMergeFilter.class);
            assertThat(api.matches(new MockHttpServletRequest("GET", "/spells"))).isFalse();
        }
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
        EditorialIdentityPort editorialIdentities() {
            return mock(EditorialIdentityPort.class);
        }

        @Bean
        EditorialPublicationResources editorialPublicationResources() {
            return mock(EditorialPublicationResources.class);
        }

        @Bean
        RestClient.Builder restClientBuilder() {
            return RestClient.builder();
        }
    }
}
