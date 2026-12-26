/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.web.codex.mapper;

import de.paladinsinn.security.NotLoggedInUserDetails;
import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.ResolvedEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.GrantedProductEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.LinkedEntryRef;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.PublicReferenceEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.PublicationContentCount;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.ColumnDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.ColumnDescriptor.CellKind;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.AttributeField;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.Attributes;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.EmbeddedReferences;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.GalleryImage;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.ImageGallery;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.Prose;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.ProseMap;
import de.paladinsinn.torg.codex.domain.catalog.FilterFacetDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityReferenceProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.markup.GameTokenProcessor;
import de.paladinsinn.torg.codex.domain.markup.MarkdownProcessor;
import de.paladinsinn.torg.codex.domain.markup.RawHtmlProcessor;
import de.paladinsinn.torg.codex.domain.markup.TorgMarkupService;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.web.codex.model.AttributeGroupViewModel;
import de.paladinsinn.torg.codex.web.codex.model.AttributeGroupViewModel.AttributeItem;
import de.paladinsinn.torg.codex.web.codex.model.DetailViewModel;
import de.paladinsinn.torg.codex.web.codex.model.GallerySectionViewModel;
import de.paladinsinn.torg.codex.web.codex.model.HomeViewModel.PublicationCard;
import de.paladinsinn.torg.codex.web.codex.model.NavContextViewModel;
import de.paladinsinn.torg.codex.web.codex.model.RenderedProseSection;
import de.paladinsinn.torg.codex.web.codex.model.TableCellViewModel;
import de.paladinsinn.torg.codex.web.codex.model.TableViewModel;
import de.paladinsinn.torg.codex.web.notification.CsrfViewModel;
import de.paladinsinn.torg.codex.web.notification.SyncIndicator;
import de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel;
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Branches of {@link CodexViewMapper} that the catalog descriptors of the free tier do not reach. The detail and
 * table descriptors here are built for the test, so every kind of section and column occurs. Gated markup is
 * rendered through the real markup pipeline for two ownership states (the free tier and an owner of
 * {@code sourcebook-aysle}), so the tests prove that censored text drops out of the page instead of leaving
 * empty sections (Principle VIII).
 */
class CodexViewMapperBranchTest {

    private static final String GATED_ONLY = "<IF:sourcebook-aysle>OWNER-ONLY</IF>";
    private static final Set<String> FREE_TIER = Set.of(OwnedProducts.FREE_TIER);
    private static final Set<String> AYSLE_OWNER = Set.of(OwnedProducts.FREE_TIER, "sourcebook-aysle");

    private final TorgMarkupService markupService = markupService();
    private final CurrentUserCensorFactory censorFactory = mock(CurrentUserCensorFactory.class);
    private final CodexViewMapper mapper = new CodexViewMapper(censorFactory);
    private final Authentication reader = new TestingAuthenticationToken("reader", null, "ROLE_DRIVETHRU_USER");

    record TestEntry(UUID id, String name, Set<String> cosms, Set<String> products, ClearanceLevel level)
            implements ProductBoundEntry {
        @Override
        public EntityType entityType() {
            return EntityType.SPELL;
        }

        @Override
        public ClearanceLevel clearanceLevel() {
            return level;
        }

        @Override
        public Set<String> cosmSlugs() {
            return cosms;
        }
    }

    @BeforeEach
    void freeTierByDefault() {
        when(censorFactory.create()).thenReturn(Censor.of(markupService, FREE_TIER));
    }

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void onlyAuthenticatedNamedCallersAreSignedIn() {
        TestingAuthenticationToken unauthenticated = new TestingAuthenticationToken("reader", null);
        unauthenticated.setAuthenticated(false);
        AnonymousAuthenticationToken anonymous = new AnonymousAuthenticationToken("key", "anonymous",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
        TestingAuthenticationToken notLoggedIn = new TestingAuthenticationToken(NotLoggedInUserDetails.INSTANCE, null,
                "ROLE_core-rulebook");

        assertThat(mapper.isSignedIn(null)).isFalse();
        assertThat(mapper.isSignedIn(unauthenticated)).isFalse();
        assertThat(mapper.isSignedIn(anonymous)).isFalse();
        assertThat(mapper.isSignedIn(notLoggedIn)).isFalse();
        assertThat(mapper.isSignedIn(reader)).isTrue();
    }

    @Test
    void anOidcSignInIsAReaderSignInOnlyWithTheLibraryOfItsProfileKey() {
        java.util.List<org.springframework.security.core.GrantedAuthority> authorities =
                AuthorityUtils.createAuthorityList("SSO");
        var oidc = new org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken(
                new org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser(authorities,
                        new org.springframework.security.oauth2.core.oidc.OidcIdToken("id", java.time.Instant.EPOCH,
                                java.time.Instant.EPOCH.plusSeconds(60), java.util.Map.of("sub", "s"))),
                authorities, "sso");
        var withLibrary = de.paladinsinn.torg.codex.api.security.CodexReaderOidcAuthentication.of(oidc,
                new de.paladinsinn.security.DriveThruUserDetails(new de.paladinsinn.drivethru.token.DrivethruToken(),
                        List.of()));

        assertThat(mapper.isReaderSignedIn(reader)).isTrue();
        assertThat(mapper.isReaderSignedIn(oidc)).isFalse();
        assertThat(mapper.isReaderSignedIn(withLibrary)).isTrue();
        assertThat(mapper.isReaderSignedIn(null)).isFalse();
    }

    @Test
    void navigationOfARequestCarriesTheCsrfTokenAndTheToastRegionOfTheNotificationSupport() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        CsrfToken token = new DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "token-1");
        request.setAttribute(CsrfToken.class.getName(), token);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        WebNotificationSupport notifications = mock(WebNotificationSupport.class);
        ToastRegionViewModel region = new ToastRegionViewModel(List.of(), "/stream", "/ack", SyncIndicator.NONE);
        when(notifications.buildReaderToastRegion(eq(request), anyBoolean())).thenReturn(region);

        NavContextViewModel withoutSupport = mapper.toNavContext(CatalogArea.SPELL, reader);
        mapper.setNotificationSupport(notifications);
        NavContextViewModel signedIn = mapper.toNavContext(CatalogArea.SPELL, reader);
        NavContextViewModel anonymous = mapper.toNavContext(CatalogArea.SPELL, null);

        assertThat(withoutSupport.toastRegion()).isEqualTo(ToastRegionViewModel.empty());
        assertThat(signedIn.csrf()).isEqualTo(new CsrfViewModel("_csrf", "X-CSRF-TOKEN", "token-1"));
        assertThat(signedIn.toastRegion()).isEqualTo(region);
        assertThat(anonymous.csrf()).isNull();
        assertThat(anonymous.toastRegion()).isEqualTo(region);
    }

    @Test
    void censoredDetailSectionsDropOutForTheFreeTierAndAppearForTheOwner() {
        GrantedProductEntry granted = granted();

        DetailViewModel freeTier = mapper.toDetailViewModel(granted, reader);
        when(censorFactory.create()).thenReturn(Censor.of(markupService, AYSLE_OWNER));
        DetailViewModel owner = mapper.toDetailViewModel(granted, reader);

        assertThat(groupTitles(freeTier)).containsExactly("Details");
        assertThat(groupTitles(owner)).containsExactly("Details", "Only gated");
        assertThat(labels(freeTier, "Details"))
                .containsExactly("Relative", "Script", "Plain web", "Secure web");
        assertThat(labels(owner, "Details"))
                .containsExactly("Gated", "Relative", "Script", "Plain web", "Secure web");
        assertThat(item(owner, "Details", "Gated").markupValue().html()).contains("OWNER-ONLY");

        assertThat(proseTitles(freeTier)).containsExactly("Effects: visible");
        assertThat(proseTitles(owner)).containsExactly("Gated prose", "Effects: gated", "Effects: visible");
        assertThat(prose(owner, "Gated prose").content().html()).contains("OWNER-ONLY");
        assertThat(freeTier.proseSections()).allSatisfy(section ->
                assertThat(section.content().html()).doesNotContain("OWNER-ONLY"));
    }

    @Test
    void onlyAbsoluteWebUrlsOfLinkFieldsBecomeLinks() {
        DetailViewModel detail = mapper.toDetailViewModel(granted(), reader);

        assertThat(item(detail, "Details", "Relative").href()).isNull();
        assertThat(item(detail, "Details", "Relative").plainValue()).isEqualTo("/spells/x");
        assertThat(item(detail, "Details", "Script").href()).isNull();
        assertThat(item(detail, "Details", "Plain web").href()).isEqualTo("http://example.org/a");
        assertThat(item(detail, "Details", "Secure web").href()).isEqualTo("HTTPS://example.org/b");
    }

    @Test
    void emptyGalleriesAndEmptyReferenceListsAreLeftOut() {
        DetailViewModel detail = mapper.toDetailViewModel(granted(), reader);

        assertThat(detail.gallerySections()).extracting(GallerySectionViewModel::title).containsExactly("Cards");
        assertThat(detail.gallerySections().getFirst().images()).hasSize(1);
        assertThat(detail.embeddedGroups()).containsOnlyKeys("Linked");
    }

    @Test
    void contentTilesOfANonPublicationReferenceHaveNoLinkEvenForSignedInReaders() {
        TestEntry entry = new TestEntry(UUID.randomUUID(), "Reference", Set.of(), Set.of(), null);
        PublicReferenceEntry reference = new PublicReferenceEntry(CatalogArea.SPELL, detailDescriptor(), entry,
                "reference", Map.of(), List.of(new PublicationContentCount(CatalogArea.SPELL, 2),
                new PublicationContentCount(CatalogArea.ITEM, 0)));

        DetailViewModel detail = mapper.toDetailViewModel(reference, reader);

        assertThat(detail.contentTiles()).singleElement().satisfies(tile -> {
            assertThat(tile.area()).isEqualTo(CatalogArea.SPELL);
            assertThat(tile.count()).isEqualTo(2);
            assertThat(tile.href()).isNull();
            assertThat(tile.ariaLabel()).isNull();
        });
        assertThat(detail.thumbnail()).isNull();
    }

    @Test
    void contentTilesOfAPublicationLinkTheFilteredCategoryOnlyForSignedInReaders() {
        Publication aysle = new Publication(UUID.fromString("00000000-0000-0000-0000-00000000a515"),
                "sourcebook-aysle", "Aysle", 0, null, Set.of());
        CatalogCategoryDescriptor<Publication> descriptor = new CatalogCategoryDescriptor<>(CatalogArea.PUBLICATION,
                Publication.class, List.of(), List.of(), List.of(), null);
        PublicReferenceEntry reference = new PublicReferenceEntry(CatalogArea.PUBLICATION, descriptor, aysle,
                aysle.slug(), Map.of(), List.of(new PublicationContentCount(CatalogArea.SPELL, 3)));

        DetailViewModel signedIn = mapper.toDetailViewModel(reference, reader);
        DetailViewModel anonymous = mapper.toDetailViewModel(reference, null);

        assertThat(signedIn.contentTiles()).singleElement().satisfies(tile -> {
            assertThat(tile.href()).isEqualTo(CatalogArea.SPELL.canonicalPath()
                    + "?publication=00000000-0000-0000-0000-00000000a515");
            assertThat(tile.ariaLabel()).isEqualTo("Browse " + CatalogArea.SPELL.displayName() + " in Aysle");
        });
        assertThat(anonymous.contentTiles()).singleElement().satisfies(tile -> {
            assertThat(tile.href()).isNull();
            assertThat(tile.ariaLabel()).isNull();
        });
    }

    @Test
    void downloadColumnsLinkOnlyExistingDownloadsAndFacetsWithoutOptionsAreSkipped() {
        TableViewModel table = mapper.toTableViewModel(publicationResult(), null);

        assertThat(table.filterPanel().groupingFacets()).isEmpty();
        assertThat(table.rows()).hasSize(2);
        TableCellViewModel withDownload = table.rows().get(0).cells().get(1);
        TableCellViewModel withoutDownload = table.rows().get(1).cells().get(1);
        assertThat(withDownload.kind()).isEqualTo(CellKind.DOWNLOAD_LINK);
        assertThat(withDownload.text()).isEqualTo("Download");
        assertThat(withDownload.href()).isEqualTo("/downloads/core.zip");
        assertThat(withoutDownload.text()).isEmpty();
        assertThat(withoutDownload.href()).isEmpty();
    }

    @Test
    void publicationTilesAreMarkedOwnedOnlyForSignedInCallersWithKnownOwnership() {
        CallerProductsPort callerProducts = () -> OwnedProducts.of(Set.of());

        List<PublicationCard> anonymous = mapper.toTableViewModel(publicationResult(), null).publicationCards();
        List<PublicationCard> withoutPort = mapper.toTableViewModel(publicationResult(), reader).publicationCards();
        mapper.setCallerProducts(callerProducts);
        List<PublicationCard> anonymousWithPort = mapper.toTableViewModel(publicationResult(), null)
                .publicationCards();
        List<PublicationCard> signedIn = mapper.toTableViewModel(publicationResult(), reader).publicationCards();

        assertThat(anonymous).extracting(PublicationCard::owned).containsExactly(false, false);
        assertThat(withoutPort).extracting(PublicationCard::owned).containsExactly(false, false);
        assertThat(anonymousWithPort).extracting(PublicationCard::owned).containsExactly(false, false);
        assertThat(signedIn).extracting(PublicationCard::codexId)
                .containsExactly(OwnedProducts.FREE_TIER, "sourcebook-aysle");
        assertThat(signedIn).extracting(PublicationCard::owned).containsExactly(true, false);
    }

    private GrantedProductEntry granted() {
        TestEntry entry = new TestEntry(UUID.randomUUID(), "Fireball", Set.of(), Set.of("sourcebook-aysle"),
                ClearanceLevel.ALPHA);
        Map<String, List<LinkedEntryRef>> references = new LinkedHashMap<>();
        references.put("Empty", List.of());
        references.put("Linked", List.of(new LinkedEntryRef(UUID.randomUUID(), "Light", "light", CatalogArea.SPELL)));
        return new GrantedProductEntry(CatalogArea.SPELL, detailDescriptor(), entry, "fireball", Map.of(), references,
                List.of());
    }

    private static CatalogCategoryDescriptor<TestEntry> detailDescriptor() {
        Map<String, String> effects = new LinkedHashMap<>();
        effects.put("missing", null);
        effects.put("blank", " ");
        effects.put("gated", GATED_ONLY);
        effects.put("visible", "Visible text");
        List<DetailSectionDescriptor<TestEntry>> sections = new ArrayList<>();
        sections.add(new Attributes<>("Details", List.of(
                AttributeField.markup("Gated", e -> GATED_ONLY),
                AttributeField.link("Relative", e -> "/spells/x"),
                AttributeField.link("Script", e -> "javascript:alert(1)"),
                AttributeField.link("Plain web", e -> " http://example.org/a "),
                AttributeField.link("Secure web", e -> "HTTPS://example.org/b"))));
        sections.add(new Attributes<>("Only gated", List.of(AttributeField.markup("Gated", e -> GATED_ONLY))));
        sections.add(new Prose<>("Missing", e -> null));
        sections.add(new Prose<>("Blank", e -> "  "));
        sections.add(new Prose<>("Gated prose", e -> GATED_ONLY));
        sections.add(new ProseMap<>("Missing map", e -> null));
        sections.add(new ProseMap<>("Empty map", e -> Map.of()));
        sections.add(new ProseMap<>("Effects", e -> effects));
        sections.add(new ImageGallery<>("No images", e -> null));
        sections.add(new ImageGallery<>("Empty images", e -> List.of()));
        sections.add(new ImageGallery<>("Cards", e -> List.of(new GalleryImage("/gated/x.webp", "Card", "Deck"))));
        sections.add(new EmbeddedReferences<>("References", CatalogArea.SPELL, e -> List.of()));
        return new CatalogCategoryDescriptor<>(CatalogArea.SPELL, TestEntry.class, List.of(), List.of(), sections,
                null);
    }

    private static CatalogBrowseResult publicationResult() {
        Publication core = new Publication(UUID.randomUUID(), OwnedProducts.FREE_TIER, "Core Rules", 0, null, Set.of());
        Publication aysle = new Publication(UUID.randomUUID(), "sourcebook-aysle", "Aysle", 0, null, Set.of());
        CatalogCategoryDescriptor<Publication> descriptor = new CatalogCategoryDescriptor<>(
                CatalogArea.PUBLICATION, Publication.class,
                List.of(ColumnDescriptor.primaryName(),
                        ColumnDescriptor.download("download", "Download",
                                p -> OwnedProducts.FREE_TIER.equals(p.codexId()) ? "/downloads/core.zip" : null)),
                List.of(FilterFacetDescriptor.cosm(),
                        FilterFacetDescriptor.grouping(GroupingDimension.CLEARANCE)),
                List.of(), null);
        return new CatalogBrowseResult(CatalogArea.PUBLICATION, descriptor,
                List.of(new ResolvedEntry(core, core.slug()), new ResolvedEntry(aysle, aysle.slug())), 2,
                List.of(), Map.of(), CatalogFilterCriteria.empty());
    }

    private static List<String> groupTitles(final DetailViewModel detail) {
        return detail.attributeGroups().stream().map(AttributeGroupViewModel::title).toList();
    }

    private static List<String> labels(final DetailViewModel detail, final String group) {
        return group(detail, group).items().stream().map(AttributeItem::label).toList();
    }

    private static AttributeItem item(final DetailViewModel detail, final String group, final String label) {
        return group(detail, group).items().stream().filter(i -> i.label().equals(label)).findFirst().orElseThrow();
    }

    private static AttributeGroupViewModel group(final DetailViewModel detail, final String title) {
        return detail.attributeGroups().stream().filter(g -> g.title().equals(title)).findFirst().orElseThrow();
    }

    private static List<String> proseTitles(final DetailViewModel detail) {
        return detail.proseSections().stream().map(RenderedProseSection::title).toList();
    }

    private static RenderedProseSection prose(final DetailViewModel detail, final String title) {
        return detail.proseSections().stream().filter(p -> p.title().equals(title)).findFirst().orElseThrow();
    }

    private static TorgMarkupService markupService() {
        ConditionalBlockProcessor conditional = new ConditionalBlockProcessor();
        EntityReferenceProcessor entities = new EntityReferenceProcessor();
        RawHtmlProcessor rawHtml = new RawHtmlProcessor();
        GameTokenProcessor tokens = new GameTokenProcessor();
        MarkdownProcessor markdown = new MarkdownProcessor();
        return new TorgMarkupService(conditional, entities, rawHtml,
                new EntityBlockProcessor((area, slug) -> Optional.empty(), conditional, entities, rawHtml, tokens,
                        markdown),
                tokens, markdown);
    }
}
