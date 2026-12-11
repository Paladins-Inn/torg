/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityReferenceProcessor;
import de.paladinsinn.torg.codex.domain.markup.GameTokenProcessor;
import de.paladinsinn.torg.codex.domain.markup.MarkdownProcessor;
import de.paladinsinn.torg.codex.domain.markup.RawHtmlProcessor;
import de.paladinsinn.torg.codex.domain.markup.TorgMarkupService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Focused test for {@link CurrentUserCensorFactory} (feature
 * {@code 001-unify-censoring-authorization}, User Story 1, FR-001/SC-005).
 *
 * <p>Proves the factory delegates ownership resolution to {@link ProductOwnershipResolver} and
 * feeds exactly that resolved set into the {@link Censor}/{@link TorgMarkupService} pipeline, and
 * that it no longer depends on the DriveThruRPG-specific {@code DriveThruUserService}.
 */
@ExtendWith(MockitoExtension.class)
class CurrentUserCensorFactoryTest {

    @Mock
    ProductOwnershipResolver resolver;

    @Mock
    TorgMarkupService markupService;

    @InjectMocks
    CurrentUserCensorFactory factory;

    @Test
    void create_passesResolverOwnedProductsIntoCensor() {
        when(resolver.current()).thenReturn(OwnedProducts.of(Set.of("core-rulebook", "sourcebook-aysle")));
        when(markupService.render(any(), any())).thenReturn("rendered");

        Censor censor = factory.create();
        censor.apply("raw");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Set<String>> captor = ArgumentCaptor.forClass(Set.class);
        verify(markupService).render(eq("raw"), captor.capture());
        assertThat(captor.getValue())
                .containsExactlyInAnyOrder("core-rulebook", "sourcebook-aysle");
    }

    @Test
    void create_withoutOwnedProducts_passesTheFreeTier() {
        when(resolver.current()).thenReturn(OwnedProducts.anonymous());
        when(markupService.render(any(), any())).thenReturn("rendered");

        factory.create().apply("raw");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Set<String>> captor = ArgumentCaptor.forClass(Set.class);
        verify(markupService).render(eq("raw"), captor.capture());
        assertThat(captor.getValue()).containsExactly(OwnedProducts.FREE_TIER);
    }

    @Test
    void create_forAnOwnerWithoutExplicitCoreAuthority_passesTheEffectiveFreeTier() {
        when(resolver.current()).thenReturn(OwnedProducts.of(Set.of("sourcebook-aysle")));
        when(markupService.render(any(), any())).thenReturn("rendered");

        factory.create().apply("raw");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Set<String>> captor = ArgumentCaptor.forClass(Set.class);
        verify(markupService).render(eq("raw"), captor.capture());
        assertThat(captor.getValue()).containsExactlyInAnyOrder("sourcebook-aysle", OwnedProducts.FREE_TIER);
    }

    @Test
    void ownerWithoutExplicitCoreAuthorityGetsCoreGatedOutputInPipelineOrder() {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "owner", null, List.of(new SimpleGrantedAuthority("ROLE_sourcebook-aysle"))));
        var conditionalProcessor = new ConditionalBlockProcessor();
        var entityProcessor = new EntityReferenceProcessor();
        var rawHtmlProcessor = new RawHtmlProcessor();
        var gameTokenProcessor = new GameTokenProcessor();
        var markdownProcessor = new MarkdownProcessor();
        TorgMarkupService pipeline = new TorgMarkupService(conditionalProcessor, entityProcessor, rawHtmlProcessor,
                new EntityBlockProcessor((area, slug) -> java.util.Optional.empty(), conditionalProcessor,
                        entityProcessor, rawHtmlProcessor, gameTokenProcessor, markdownProcessor),
                gameTokenProcessor, markdownProcessor);
        try {
            String rendered = new CurrentUserCensorFactory(new ProductOwnershipResolver(), pipeline).create()
                    .apply("<IF:core-rulebook>**Core** passage</IF><IF:!core-rulebook>Upsell</IF>");

            assertThat(rendered).contains("<strong>Core</strong> passage").doesNotContain("Upsell");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void factory_hasNoDriveThruUserServiceDependency() {
        assertThat(Arrays.stream(CurrentUserCensorFactory.class.getDeclaredFields())
                .map(Field::getType)
                .map(Class::getName))
                .as("censoring path must not depend on the DriveThruRPG-specific user service")
                .noneMatch(name -> name.contains("DriveThruUserService"));
    }
}
