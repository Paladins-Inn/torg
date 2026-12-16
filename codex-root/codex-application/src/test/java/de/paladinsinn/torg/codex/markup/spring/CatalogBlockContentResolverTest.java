/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.markup.spring;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.service.CatalogBrowseService;
import de.paladinsinn.torg.codex.application.service.CatalogBrowseService.AreaSource;
import de.paladinsinn.torg.codex.application.service.CatalogQueryService;
import de.paladinsinn.torg.codex.application.service.RestrictedCatalogQueryService;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.Prose;
import de.paladinsinn.torg.codex.domain.markup.BlockContentResolver.BlockContent;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Tag;
import de.paladinsinn.torg.codex.domain.model.Threat;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogBlockContentResolverTest {

    private static final UUID THREAT_ID = UUID.randomUUID();
    private static final UUID ITEM_ID = UUID.randomUUID();
    private static final UUID ITEM_FALLBACK_ID = UUID.randomUUID();
    private static final UUID TAG_ID = UUID.randomUUID();

    private final Threat ape = new Threat(
            THREAT_ID, "Ape", ClearanceLevel.ALPHA, Set.of("sourcebook-orrorsh"), Set.of("orrorsh"),
            false, "", "", "",
            "", "", "", "", "",
            Map.of(), "", "", "",
            "9", "3", "5",
            List.of(), List.of(), "",
            Map.of(), null);

    private final Item maskNoStats = new Item(
            ITEM_ID, "Mask", ClearanceLevel.ALPHA, Set.of("core-rulebook"), "", Set.of("orrorsh"),
            null, null, null, null, null, null, null, null, null, "A plain mask.", null);

    /** No attribute values and a blank primary description, but a non-blank secondary prose section. */
    private final Item cloakFallbackProse = new Item(
            ITEM_FALLBACK_ID, "Cloak", ClearanceLevel.ALPHA, Set.of("core-rulebook"), "", Set.of("orrorsh"),
            null, null, null, null, null, null, null, null, "Shimmers faintly.", "", null);

    /** Neither an Attributes section nor any Prose section (ADR-030 "no content at all" edge case). */
    private final Tag unparented = new Tag(TAG_ID, "Unparented", ClearanceLevel.ALPHA, null, null);

    private final Publication orrorshBook = new Publication(
            UUID.randomUUID(), "sourcebook-orrorsh", "Orrorsh Sourcebook", 111222, null, Set.of(111222));

    /**
     * Resolver seeing only the given owned products, wired with the real production classes
     * (ADR-030: the single, canonical DRM decision), never a bespoke authorization shortcut.
     */
    private CatalogBlockContentResolver resolverFor(final Set<String> owned) {
        var browse = new CatalogBrowseService(List.of(
                AreaSource.restricted(CatalogArea.THREAT, new RestrictedCatalogQueryService<>(
                        EntityType.THREAT, port(List.of(ape)), () -> OwnedProducts.of(owned),
                        (area, id, name) -> { }, new CatalogAccessPolicy(), CatalogUsageObserver.NO_OP)),
                AreaSource.restricted(CatalogArea.ITEM, new RestrictedCatalogQueryService<>(
                        EntityType.ITEM, port(List.of(maskNoStats, cloakFallbackProse)), () -> OwnedProducts.of(owned),
                        (area, id, name) -> { }, new CatalogAccessPolicy(), CatalogUsageObserver.NO_OP)),
                AreaSource.tags(new CatalogQueryService<>(CatalogArea.TAG, port(List.of(unparented)), CatalogUsageObserver.NO_OP)),
                AreaSource.publications(new CatalogQueryService<>(
                        CatalogArea.PUBLICATION, port(List.of(orrorshBook)), CatalogUsageObserver.NO_OP))
        ), CatalogUsageObserver.NO_OP);
        return new CatalogBlockContentResolver(browse);
    }

    @Test
    void ownerSeesAttributesAndDefensesFields() {
        BlockContent content = resolverFor(Set.of("sourcebook-orrorsh")).resolve("threat", "ape").orElseThrow();

        assertThat(content.locked()).isFalse();
        assertThat(content.title()).isEqualTo("Ape");
        assertThat(content.detailPath()).isEqualTo("/threats/ape");
        assertThat(content.fields()).extracting(f -> f.label() + "=" + f.rawValue())
                .contains("Toughness=9", "Wounds=5");
    }

    @Test
    void nonOwnerOfTheSameEntrySeesALockedTeaserNotTheAttributes() {
        BlockContent content = resolverFor(Set.of()).resolve("threat", "ape").orElseThrow();

        assertThat(content.locked()).isTrue();
        assertThat(content.title()).isEqualTo("Ape");
        assertThat(content.fields()).isEmpty();
        assertThat(content.proseRawMarkup()).isNull();
    }

    @Test
    void lockedTeaserPrefersTheRegisteredPublicationNameOverTheBareCodexId() {
        BlockContent content = resolverFor(Set.of()).resolve("threat", "ape").orElseThrow();
        assertThat(content.requiredProductLabels()).containsExactly("Orrorsh Sourcebook");
    }

    @Test
    void lockedTeaserFallsBackToTheBareCodexIdWhenNoPublicationIsRegistered() {
        var browse = new CatalogBrowseService(List.of(
                AreaSource.restricted(CatalogArea.THREAT, new RestrictedCatalogQueryService<>(
                        EntityType.THREAT, port(List.of(ape)), OwnedProducts::anonymous,
                        (area, id, name) -> { }, new CatalogAccessPolicy(), CatalogUsageObserver.NO_OP))
        ), CatalogUsageObserver.NO_OP);

        BlockContent content = new CatalogBlockContentResolver(browse).resolve("threat", "ape").orElseThrow();

        assertThat(content.requiredProductLabels()).containsExactly("sourcebook-orrorsh");
    }

    @Test
    void itemWithNoAttributeValuesFallsBackToDescriptiveText() {
        BlockContent content = resolverFor(Set.of("core-rulebook")).resolve("item", "mask").orElseThrow();

        assertThat(content.locked()).isFalse();
        assertThat(content.fields()).isEmpty();
        assertThat(content.proseRawMarkup()).isEqualTo("A plain mask.");
    }

    @Test
    void itemWithOnlyASecondaryProseSectionFallsBackToIt() {
        BlockContent content = resolverFor(Set.of("core-rulebook")).resolve("item", "cloak").orElseThrow();

        assertThat(content.locked()).isFalse();
        assertThat(content.fields()).isEmpty();
        assertThat(content.proseRawMarkup()).isEqualTo("Shimmers faintly.");
    }

    @Test
    void publicReferenceAreaWithNeitherAttributesNorProseRendersEmptyContent() {
        // Tag has no DRM at all (not a ProductBoundEntry) and its descriptor declares only
        // embedded references, no Attributes and no Prose section.
        BlockContent content = resolverFor(Set.of()).resolve("tag", "unparented").orElseThrow();

        assertThat(content.locked()).isFalse();
        assertThat(content.title()).isEqualTo("Unparented");
        assertThat(content.fields()).isEmpty();
        assertThat(content.proseRawMarkup()).isNull();
    }

    @Test
    void proseSectionWithANullTitleIsTreatedAsThePrimaryDescription() {
        // No registered descriptor ever passes a null Prose title (always "" or a real heading);
        // this pins the defensive null-check's behavior directly against a hand-built descriptor.
        var descriptor = new CatalogCategoryDescriptor<CatalogEntry>(
                CatalogArea.TAG, CatalogEntry.class, List.of(), List.of(),
                List.of(new Prose<>(null, e -> "Null-titled body")), null);
        CatalogBrowseQuery stubQuery = new CatalogBrowseQuery() {
            @Override
            public CatalogBrowseResult browse(final CatalogArea area, final CatalogFilterCriteria criteria) {
                throw new UnsupportedOperationException();
            }

            @Override
            public java.util.Optional<CatalogBrowseResult> browseMembers(
                    final CatalogArea listArea, final String listKey, final CatalogFilterCriteria criteria) {
                throw new UnsupportedOperationException();
            }

            @Override
            public CatalogDetailResult findDetail(final CatalogArea area, final String slugOrId) {
                return new CatalogDetailResult.PublicReferenceEntry(
                        area, descriptor, unparented, "unparented", Map.of());
            }
        };

        BlockContent content = new CatalogBlockContentResolver(stubQuery).resolve("tag", "unparented").orElseThrow();

        assertThat(content.proseRawMarkup()).isEqualTo("Null-titled body");
    }

    @Test
    void whenTheOnlyProseIsSecondaryTheFirstNonBlankOneWinsOverLaterOnes() {
        // No registered descriptor currently has two non-blank secondary Prose sections with a
        // blank primary one; this pins the first-wins tie-break directly via a hand-built descriptor.
        var descriptor = new CatalogCategoryDescriptor<CatalogEntry>(
                CatalogArea.TAG, CatalogEntry.class, List.of(), List.of(),
                List.of(
                        new Prose<>("", e -> ""),
                        new Prose<>("First", e -> "First body"),
                        new Prose<>("Second", e -> "Second body")),
                null);
        CatalogBrowseQuery stubQuery = new CatalogBrowseQuery() {
            @Override
            public CatalogBrowseResult browse(final CatalogArea area, final CatalogFilterCriteria criteria) {
                throw new UnsupportedOperationException();
            }

            @Override
            public java.util.Optional<CatalogBrowseResult> browseMembers(
                    final CatalogArea listArea, final String listKey, final CatalogFilterCriteria criteria) {
                throw new UnsupportedOperationException();
            }

            @Override
            public CatalogDetailResult findDetail(final CatalogArea area, final String slugOrId) {
                return new CatalogDetailResult.PublicReferenceEntry(
                        area, descriptor, unparented, "unparented", Map.of());
            }
        };

        BlockContent content = new CatalogBlockContentResolver(stubQuery).resolve("tag", "unparented").orElseThrow();

        assertThat(content.proseRawMarkup()).isEqualTo("First body");
    }

    @Test
    void publicationAreaIsNeverLockedRegardlessOfOwnedProducts() {
        BlockContent content = resolverFor(Set.of()).resolve("publication", "sourcebook-orrorsh").orElseThrow();

        assertThat(content.locked()).isFalse();
        assertThat(content.title()).isEqualTo("Orrorsh Sourcebook");
    }

    @Test
    void unknownAreaTagResolvesToEmpty() {
        assertThat(resolverFor(Set.of()).resolve("not-a-real-area", "anything")).isEmpty();
    }

    @Test
    void unknownSlugInAKnownAreaResolvesToEmpty() {
        assertThat(resolverFor(Set.of("sourcebook-orrorsh")).resolve("threat", "does-not-exist")).isEmpty();
    }

    private static <T extends CatalogEntry> CatalogPersistencePort<T> port(final List<T> items) {
        return new CatalogPersistencePort<>() {
            @Override
            public List<T> findAll() {
                return items;
            }

            @Override
            public Optional<T> findById(final UUID id) {
                return items.stream().filter(i -> i.id().equals(id)).findFirst();
            }

            @Override
            public List<T> findByCosm(final String cosm) {
                return items.stream().filter(i -> i.cosmSlugs().contains(cosm)).toList();
            }
        };
    }
}
