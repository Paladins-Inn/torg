/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Change;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException.Reason;
import de.paladinsinn.torg.codex.application.port.in.EditorialPreview.Ownership;
import de.paladinsinn.torg.codex.application.port.in.EditorialPreview.Rendering;
import de.paladinsinn.torg.codex.application.port.in.EditorialPreview.Section;
import de.paladinsinn.torg.codex.application.port.in.EditorialPreview.Visibility;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationRegistry;
import de.paladinsinn.torg.codex.application.port.out.EditorialReferenceLookup;
import de.paladinsinn.torg.codex.application.port.out.EditorialRelationshipLookup;
import de.paladinsinn.torg.codex.domain.access.AccessDecision;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityReferenceProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.markup.GameTokenProcessor;
import de.paladinsinn.torg.codex.domain.markup.MarkdownProcessor;
import de.paladinsinn.torg.codex.domain.markup.RawHtmlProcessor;
import de.paladinsinn.torg.codex.domain.markup.TorgMarkupService;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.Tag;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.publication;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.query;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.restricted;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Browser preview of editorial drafts (ADR-026): the simulated reader starts from the free tier, may only own
 * publications the draft uses within the editor's grants, and sees exactly what a real reader with those products
 * would see, rendered through the same gating and sanitizing markup pipeline, without any side effect on stored data
 * or the security context.
 */
class EditorialDraftPreviewTest {

    private static final String AYSLE = "sourcebook-aysle";
    private static final String THARKOLD = "sourcebook-tharkold";
    private static final String FREE = OwnedProducts.FREE_TIER;
    private static final EditorialScope.Grants CHIEF = new EditorialScope.Grants(true, Set.of());
    private static final String GATED_TEXT = "Open lore.\n\n<IF:sourcebook-aysle>**Secret** Aysle lore.</IF>"
            + "<IF:!sourcebook-aysle>Buy the Aysle sourcebook.</IF>";

    private final Publication core = publication(FREE, "Core Rulebook");
    private final Publication aysle = publication(AYSLE, "Aysle");
    private final Publication tharkold = publication(THARKOLD, "Tharkold");
    private final Spell freeSpell = new Spell(id("spell:free"), "Free Bolt", null, Set.of(FREE), null, Map.of(),
            "<IF:sourcebook-aysle>1 round</IF>", null, null, null, GATED_TEXT, null);
    private final Spell aysleSpell = new Spell(id("spell:aysle"), "Aysle Ward", null, Set.of(AYSLE), null, Map.of(),
            "1 round", null, null, null, "Ward text.", null);
    private final Spell tharkoldSpell = new Spell(id("spell:tharkold"), "Tharkold Hex", null, Set.of(THARKOLD), null,
            Map.of(), null, null, null, null, "Hex text.", null);
    private final Tag magic = new Tag(id("tag:magic"), "Magic", null, null, null);

    private EditorialScope.Grants grants = CHIEF;
    private final EditorialPermissionsPort permissions = operation -> grants;
    private final EditorialCatalogWritePort writer = mock(EditorialCatalogWritePort.class);
    private final EditorialPublicationRegistry registry = mock(EditorialPublicationRegistry.class);
    private final EditorialReferenceLookup references = mock(EditorialReferenceLookup.class);
    private final TorgMarkupService markup = new TorgMarkupService(new ConditionalBlockProcessor(),
            new EntityReferenceProcessor(), new RawHtmlProcessor(), new EntityBlockProcessor((area, slug) ->
            Optional.empty(), new ConditionalBlockProcessor(), new EntityReferenceProcessor(), new RawHtmlProcessor(),
            new GameTokenProcessor(), new MarkdownProcessor()), new GameTokenProcessor(), new MarkdownProcessor());
    private final Authentication reader = new TestingAuthenticationToken("reader", "n/a", "ROLE_" + THARKOLD);
    private EditorialDraftPreview preview;

    @BeforeEach
    void setUp() {
        EditorialSources sources = EditorialSources.builder(query(List.of(tharkold, core, aysle)), permissions)
                .restricted(CatalogArea.SPELL, restricted(EntityType.SPELL, List.of(freeSpell, aysleSpell,
                        tharkoldSpell), permissions))
                .tags(query(List.of(magic)))
                .build();
        EditorialCatalogService catalog = new EditorialCatalogService(sources, permissions, Optional::empty, writer,
                references, registry, new EditorialRelationships(sources, mock(EditorialRelationshipLookup.class),
                writer), new EditorialMarkupValidator(references));
        when(references.knownPublications(any())).thenAnswer(invocation -> {
            Set<String> known = new HashSet<>(invocation.<Set<String>>getArgument(0));
            known.retainAll(Set.of(FREE, AYSLE, THARKOLD));
            return known;
        });
        preview = new EditorialDraftPreview(catalog, markup, new CatalogAccessPolicy(), new ConditionalBlockProcessor());
        SecurityContextHolder.getContext().setAuthentication(reader);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static Change change(final String key, final Object value) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put(key, value);
        return new Change(values, null);
    }

    private static Section section(final Rendering rendering, final String label) {
        return rendering.sections().stream().filter(section -> section.label().equals(label)).findFirst().orElse(null);
    }

    /** What a real reader owning the given products sees of a product-bound record's Markdown text. */
    private String readerHtml(final String text, final Set<String> owned) {
        return markup.render(text, OwnedProducts.of(owned).codexIds());
    }

    @Test
    void gatedMarkupDiffersBetweenTheFreeTierAndASimulatedOwnerAndMatchesTheReaderPipeline() {
        Rendering anonymous = preview.preview("spells", freeSpell.id(), change("name", "Free Bolt"), Set.of());
        Rendering owner = preview.preview("spells", freeSpell.id(), change("name", "Free Bolt"), Set.of(AYSLE));

        assertThat(anonymous.visibility()).isEqualTo(Visibility.READABLE);
        assertThat(owner.visibility()).isEqualTo(Visibility.READABLE);
        assertThat(section(anonymous, "Text").html()).contains("Buy the Aysle sourcebook.").doesNotContain("Secret");
        assertThat(section(owner, "Text").html()).contains("<strong>Secret</strong> Aysle lore.")
                .doesNotContain("Buy the Aysle");
        assertThat(section(anonymous, "Text").html()).isNotEqualTo(section(owner, "Text").html());

        assertThat(section(anonymous, "Text").html()).isEqualTo(readerHtml(GATED_TEXT, Set.of()));
        assertThat(section(owner, "Text").html()).isEqualTo(readerHtml(GATED_TEXT, Set.of(AYSLE)));
        assertThat(section(owner, "Casting time")).isEqualTo(new Section("Casting time", null, "1 round"));
        assertThat(section(anonymous, "Casting time")).isNull();

        assertThat(anonymous.simulatedProducts()).containsExactly(FREE);
        assertThat(owner.simulatedProducts()).containsExactly(FREE, AYSLE);
        assertThat(anonymous.ownerships()).containsExactly(new Ownership(AYSLE, "Aysle", false));
        assertThat(owner.ownerships()).containsExactly(new Ownership(AYSLE, "Aysle", true));
    }

    @Test
    void entryGatingOfTheDraftMatchesTheReaderAccessPolicy() {
        CatalogAccessPolicy policy = new CatalogAccessPolicy();
        Rendering teaser = preview.preview("spells", aysleSpell.id(), change("text", "Ward text, revised."), null);
        Rendering granted = preview.preview("spells", aysleSpell.id(), change("text", "Ward text, revised."),
                Set.of(AYSLE));

        assertThat(policy.decide(aysleSpell, OwnedProducts.of(Set.of()))).isEqualTo(AccessDecision.TEASER);
        assertThat(teaser.visibility()).isEqualTo(Visibility.TEASER);
        assertThat(teaser.sections()).isEmpty();
        assertThat(policy.decide(aysleSpell, OwnedProducts.of(Set.of(AYSLE)))).isEqualTo(AccessDecision.GRANTED);
        assertThat(granted.visibility()).isEqualTo(Visibility.READABLE);
        assertThat(section(granted, "Text").html()).isEqualTo(readerHtml("Ward text, revised.", Set.of(AYSLE)));
        assertThat(section(granted, "Casting time").text()).isEqualTo("1 round");
    }

    @Test
    void blankRenderingsAreOmittedAndPublicReferenceDraftsAreAlwaysReadable() {
        Change onlyGated = change("text", "<IF:sourcebook-aysle>Owners only.</IF>");

        Rendering anonymous = preview.preview("spells", freeSpell.id(), onlyGated, Set.of());
        Rendering owner = preview.preview("spells", freeSpell.id(), onlyGated, Set.of(AYSLE));
        Rendering tag = preview.preview("tags", magic.id(), change("name", "Magic 2"), Set.of());

        assertThat(anonymous.visibility()).isEqualTo(Visibility.READABLE);
        assertThat(anonymous.sections()).isEmpty();
        assertThat(owner.sections()).extracting(Section::html)
                .contains(readerHtml("<IF:sourcebook-aysle>Owners only.</IF>", Set.of(AYSLE)));
        assertThat(tag.visibility()).isEqualTo(Visibility.READABLE);
        assertThat(tag.sections()).isEmpty();
    }

    @Test
    void ownershipOfPublicationsTheDraftDoesNotUseOrTheFreeTierCannotBeSimulated() {
        EditorialCatalogException unused = catchThrowableOfType(EditorialCatalogException.class,
                () -> preview.preview("spells", freeSpell.id(), change("name", "Free Bolt"), Set.of(THARKOLD)));
        EditorialCatalogException free = catchThrowableOfType(EditorialCatalogException.class,
                () -> preview.preview("spells", freeSpell.id(), change("name", "Free Bolt"), Set.of(FREE)));

        assertThat(unused.reason()).isEqualTo(Reason.DENIED);
        assertThat(unused).hasMessageStartingWith("Only publications this draft uses");
        assertThat(free.reason()).isEqualTo(Reason.DENIED);
    }

    @Test
    void editorsCannotPreviewRecordsOrPublicationsOutsideTheirGrants() {
        grants = new EditorialScope.Grants(false, Set.of(AYSLE));

        EditorialCatalogException hidden = catchThrowableOfType(EditorialCatalogException.class,
                () -> preview.preview("spells", tharkoldSpell.id(), change("text", "x"), Set.of()));
        EditorialCatalogException foreign = catchThrowableOfType(EditorialCatalogException.class,
                () -> preview.preview("spells", aysleSpell.id(),
                        change("text", "<IF:sourcebook-tharkold>x</IF>"), Set.of(THARKOLD)));

        assertThat(hidden.reason()).isEqualTo(Reason.NOT_FOUND);
        assertThat(foreign.reason()).isEqualTo(Reason.DENIED);
        assertThat(preview.preview("spells", aysleSpell.id(), change("text", "Scoped."), Set.of(AYSLE)).visibility())
                .isEqualTo(Visibility.READABLE);
    }

    @Test
    void previewsLeaveStoredRecordsPublicationsAndTheSecurityContextUntouched() {
        preview.preview("spells", freeSpell.id(), change("text", "Changed <IF:sourcebook-aysle>x</IF>"), Set.of(AYSLE));
        preview.preview("spells", null, new Change(Map.of("name", "Draft", "publications", List.of(AYSLE)), null),
                Set.of(AYSLE));

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(reader);
        assertThat(reader.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_" + THARKOLD);
        assertThat(freeSpell.text()).isEqualTo(GATED_TEXT);
        verify(writer, never()).create(any(), any(), any(), any());
        verify(writer, never()).update(any(), any(), org.mockito.ArgumentMatchers.anyLong(), any(), any());
        verifyNoInteractions(registry);
    }
}
