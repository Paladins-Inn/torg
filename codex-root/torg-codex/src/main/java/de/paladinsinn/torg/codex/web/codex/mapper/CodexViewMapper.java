/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.mapper;

import de.paladinsinn.security.NotLoggedInUserDetails;
import de.paladinsinn.torg.codex.api.security.CodexSignIns;
import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.*;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.FacetOption;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.PublicationSelection;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.ResolvedEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.LinkedEntryRef;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.RequiredProductRef;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria.PublicationFilter;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria.SortDirection;
import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.*;
import de.paladinsinn.torg.codex.domain.catalog.ColumnDescriptor.CellKind;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.AttributeField;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.Attributes;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.Prose;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.ProseMap;
import de.paladinsinn.torg.codex.domain.deck.DeckType;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.content.article.ArticleLanguage;
import de.paladinsinn.torg.core.domain.article.Article;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.web.codex.model.*;
import de.paladinsinn.torg.codex.web.codex.model.AttributeGroupViewModel.AttributeItem;
import de.paladinsinn.torg.codex.web.codex.model.DetailViewModel.DetailHeader;
import de.paladinsinn.torg.codex.web.codex.model.DetailViewModel.PublicationContentTile;
import de.paladinsinn.torg.codex.web.codex.model.FilterPanelViewModel.GroupingFacetGroup;
import de.paladinsinn.torg.codex.web.codex.model.PaginationViewModel.PageLink;
import de.paladinsinn.torg.codex.web.codex.model.PaginationViewModel.QueryParam;
import de.paladinsinn.torg.codex.web.codex.model.PaginationViewModel.SizeOption;
import de.paladinsinn.torg.codex.web.codex.model.HomeViewModel.CategoryCard;
import de.paladinsinn.torg.codex.web.codex.model.HomeViewModel.PublicationCard;
import de.paladinsinn.torg.codex.web.codex.model.TableViewModel.ColumnHeaderViewModel;
import de.paladinsinn.torg.codex.web.codex.model.TableViewModel.PublicationFilterStatus;
import de.paladinsinn.torg.codex.web.notification.CsrfViewModel;
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.*;

/**
 * Maps generic application browse/overview/detail results and category metadata descriptors into
 * reader UI view models (FR-016, W3).
 *
 * <p>Never accesses {@code ProductOwnershipResolver} or {@code GrantedAuthority} directly;
 * prose censoring is obtained exclusively through {@link CurrentUserCensorFactory}, the "owned" marker of
 * publication tiles exclusively through {@link CallerProductsPort}.
 */
@Component
@RequiredArgsConstructor
public class CodexViewMapper {

    /** Number of page links on each side of the shown page in the pagination bar. */
    private static final int PAGE_WINDOW = 2;
    /** The editorial pages of the entries (ADR-025). */
    private static final String EDITORIAL_BASE = "/admin/catalog/";

    private final CurrentUserCensorFactory censorFactory;

    @Setter(onMethod_ = @Autowired(required = false))
    private WebNotificationSupport notificationSupport;

    /** Ownership of the caller for the "owned" marker of publication tiles; without it no tile is marked. */
    @Setter(onMethod_ = @Autowired(required = false))
    private CallerProductsPort callerProducts;

    public boolean isSignedIn(final Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)
                && !(authentication.getPrincipal() instanceof NotLoggedInUserDetails);
    }

    /**
     * @param authentication the caller (nullable)
     * @return whether the caller signed in as a reader with a DriveThruRPG library: with the DriveThruRPG key, or
     *         with OpenID Connect and the key of the user profile (ADR-064). An OpenID Connect sign-in without a
     *         library is no reader sign-in; it has only the user menu.
     */
    public boolean isReaderSignedIn(final Authentication authentication) {
        return isSignedIn(authentication)
                && (!CodexSignIns.browserSso(authentication) || CodexSignIns.readerLibrary(authentication));
    }

    public NavContextViewModel toNavContext(final CatalogArea activeArea, final Authentication authentication) {
        boolean signedIn = isReaderSignedIn(authentication);
        NavContextViewModel nav = NavContextViewModel.create(activeArea, signedIn);
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            var request = attrs.getRequest();
            if (isSignedIn(authentication)) {
                nav = nav.withCsrf(CsrfViewModel.fromRequest(request));
            }
            if (notificationSupport != null) {
                nav = nav.withToastRegion(notificationSupport.buildReaderToastRegion(request, signedIn));
            }
        }
        return nav;
    }

    public HomeViewModel toHomeViewModel(final CodexHomeOverview overview, final Authentication authentication) {
        NavContextViewModel nav = toNavContext(null, authentication);
        List<CategoryCard> cards = overview.categories().stream()
                .map(c -> new CategoryCard(c.area(), c.accessibleCount()))
                .toList();
        // The "owned" marker needs a signed-in caller; anonymous visitors only get the free tier.
        boolean signedIn = isSignedIn(authentication);
        List<PublicationCard> owned = overview.ownedPublications().stream()
                .map(pub -> toPublicationCard(pub, CatalogArea.PUBLICATION.detailPath(pub.slug()), signedIn))
                .toList();
        List<PublicationCard> missing = overview.missingPublications().stream()
                .map(pub -> toPublicationCard(pub, CatalogArea.PUBLICATION.detailPath(pub.slug()), false))
                .toList();
        int roundedPercent = (int) Math.round(overview.unlockedPercentage());
        return new HomeViewModel(nav, cards, owned, missing, roundedPercent);
    }

    /** Maps a browse result to the first page with the default page size. */
    public TableViewModel toTableViewModel(final CatalogBrowseResult result, final Authentication authentication) {
        return toTableViewModel(result, authentication, CatalogPageRequest.DEFAULT);
    }

    /**
     * Maps a browse result to a table view model. With more matching entries than the smallest page size
     * ({@link PageSize#isSelectable(long)}), only the requested page is mapped and the model carries a pagination bar; a page beyond the last page
     * shows the last page.
     *
     * @param result         sorted and filtered browse result
     * @param authentication caller (nullable)
     * @param pageRequest    requested page and page size
     * @return the table view model
     */
    public TableViewModel toTableViewModel(final CatalogBrowseResult result, final Authentication authentication,
                                           final CatalogPageRequest pageRequest) {
        return toTableViewModel(result, authentication, pageRequest, result.area().canonicalPath());
    }

    /**
     * Maps a browse result to a table view model that a page with the path {@code basePath} shows, for example the
     * member table of a list detail page. The filter, sort, page, and reset links of the table lead to
     * {@code basePath}.
     *
     * @param result         sorted and filtered browse result
     * @param authentication caller (nullable)
     * @param pageRequest    requested page and page size
     * @param basePath       path of the page that shows the table, without query
     * @return the table view model
     */
    @SuppressWarnings("unchecked")
    public TableViewModel toTableViewModel(final CatalogBrowseResult result, final Authentication authentication,
                                           final CatalogPageRequest pageRequest, final String basePath) {
        CatalogArea area = result.area();
        CatalogFilterCriteria criteria = result.appliedCriteria();
        CatalogCategoryDescriptor<CatalogEntry> descriptor =
                (CatalogCategoryDescriptor<CatalogEntry>) result.descriptor();

        Map<String, String> cosmLabels = new LinkedHashMap<>();
        for (FacetOption cosmOpt : result.availableCosms()) {
            cosmLabels.put(cosmOpt.key(), cosmOpt.label());
        }

        List<GroupingFacetGroup> groupingGroups = new ArrayList<>();
        for (FilterFacetDescriptor facet : descriptor.facets()) {
            if (!facet.cosmFacet()) {
                GroupingDimension dim = facet.dimension();
                List<FacetOption> opts = result.availableFacets().getOrDefault(dim, List.of());
                if (!opts.isEmpty()) {
                    groupingGroups.add(new GroupingFacetGroup(dim, dim.getQueryParam(), dim.getDisplayName(), opts));
                }
            }
        }

        String publicationParam = toPublicationParam(criteria.publication());
        String clearPublicationUrl = publicationParam != null
                ? buildCategoryUrl(basePath, criteria, null, criteria.sortKey(), criteria.direction())
                : null;

        // The badge of the collapsible facets counts the selected options that the panel shows; the search
        // text and the publication filter stay outside of it.
        List<GroupingFacetGroup> groupingFacets = List.copyOf(groupingGroups);
        int activeFacetCount = FilterPanelViewModel.countSelected(
                result.availableCosms(), groupingFacets, result.availableTags());
        FilterPanelViewModel filterPanel = new FilterPanelViewModel(
                basePath,
                criteria.query(),
                result.availableCosms(),
                groupingFacets,
                criteria.sortKey(),
                criteria.direction().paramValue(),
                criteria.hasActiveFilters(),
                publicationParam,
                clearPublicationUrl,
                result.availableTags(),
                activeFacetCount);

        PublicationFilterStatus pubStatus = switch (result.publicationSelection()) {
            case PublicationSelection.None ignored -> null;
            case PublicationSelection.Selected s -> new PublicationFilterStatus(s.displayName(), false);
            case PublicationSelection.Unavailable ignored -> new PublicationFilterStatus(null, true);
        };

        List<ColumnHeaderViewModel> headers = descriptor.columns().stream()
                .map(col -> toColumnHeader(basePath, col, criteria))
                .toList();

        List<ResolvedEntry> entries = result.entries();
        int matching = entries.size();
        PaginationViewModel pagination = null;
        if (PageSize.isSelectable(matching)) {
            int limit = pageRequest.limit(matching);
            int totalPages = (matching + limit - 1) / limit;
            int page = Math.min(pageRequest.page(), totalPages);
            int from = (page - 1) * limit;
            int to = Math.min(from + limit, matching);
            pagination = toPagination(basePath, criteria, pageRequest, page, totalPages, from + 1, to, matching);
            entries = entries.subList(from, to);
        }

        Censor censor = censorFactory.create();
        List<TableRowViewModel> rows = entries.stream()
                .map(resolved -> toTableRow(area, descriptor, resolved, cosmLabels, censor))
                .toList();

        return new TableViewModel(
                toNavContext(area, authentication),
                area,
                filterPanel,
                headers,
                rows,
                matching,
                result.totalAccessibleInCategory(),
                pubStatus,
                toPublicationCards(area, entries, authentication),
                pagination,
                basePath);
    }

    /** Builds the pagination bar; page links repeat {@code size} only if the reader chose it in this request. */
    private PaginationViewModel toPagination(
            final String basePath,
            final CatalogFilterCriteria criteria,
            final CatalogPageRequest pageRequest,
            final int page,
            final int totalPages,
            final int from,
            final int to,
            final int matching) {
        String publicationParam = toPublicationParam(criteria.publication());
        String size = pageRequest.explicitSize() ? pageRequest.size() : null;
        List<PageLink> links = new ArrayList<>();
        for (int number = Math.max(1, page - PAGE_WINDOW); number <= Math.min(totalPages, page + PAGE_WINDOW);
             number++) {
            links.add(new PageLink(number, buildPageUrl(basePath, criteria, publicationParam, number, size),
                    number == page));
        }
        List<QueryParam> stateParams = new ArrayList<>();
        categoryUrlBuilder(basePath, criteria, publicationParam, criteria.sortKey(), criteria.direction())
                .build().getQueryParams()
                .forEach((name, values) -> values.forEach(value -> stateParams.add(new QueryParam(name, value))));
        List<SizeOption> sizes = CatalogPageRequest.SIZES.stream()
                .map(value -> new SizeOption(value, CatalogPageRequest.ALL.equals(value) ? "All" : value,
                        value.equals(pageRequest.size())))
                .toList();
        boolean first = page == 1;
        boolean last = page == totalPages;
        return new PaginationViewModel(
                from,
                to,
                matching,
                page,
                totalPages,
                first ? null : buildPageUrl(basePath, criteria, publicationParam, 1, size),
                first ? null : buildPageUrl(basePath, criteria, publicationParam, page - 1, size),
                last ? null : buildPageUrl(basePath, criteria, publicationParam, page + 1, size),
                last ? null : buildPageUrl(basePath, criteria, publicationParam, totalPages, size),
                List.copyOf(links),
                basePath,
                List.copyOf(stateParams),
                sizes);
    }

    private String buildPageUrl(
            final String basePath,
            final CatalogFilterCriteria criteria,
            final String publicationParam,
            final int page,
            final String size) {
        UriComponentsBuilder builder = categoryUrlBuilder(
                basePath, criteria, publicationParam, criteria.sortKey(), criteria.direction());
        builder.queryParam("page", page);
        if (size != null) {
            builder.queryParam("size", size);
        }
        return builder.encode().toUriString();
    }

    public DetailViewModel toDetailViewModel(
            final CatalogDetailResult.GrantedProductEntry granted,
            final Authentication authentication) {
        List<PublicationLinkViewModel> pubLinks = mapPublications(
                granted.entry().productCodexIds(), granted.publications());
        return buildDetailViewModel(
                toNavContext(granted.area(), authentication),
                granted.descriptor(),
                granted.entry(),
                granted.canonicalSlug(),
                granted.cosmLabels(),
                granted.embeddedReferences(),
                pubLinks).withTags(tagBadges(granted.area(), granted.tags()))
                .withEditUrl(editUrl(granted.area(), granted.entry().id(), authentication));
    }

    /**
     * The address of the editorial page of an entry for the button <strong>Edit</strong> (ADR-025). The button depends only
     * on the role and reads no data; the editorial page checks the scope of the record. A card deck has no such page.
     *
     * @param area           the area of the entry
     * @param id             the entry
     * @param authentication the caller; may be {@code null}
     * @return the address; {@code null} if the caller has no editorial role or the area is the card decks
     */
    private static String editUrl(final CatalogArea area, final UUID id, final Authentication authentication) {
        return area == CatalogArea.DECK || !CodexSignIns.editorial(authentication)
                ? null : EDITORIAL_BASE + area.slug() + "/" + id;
    }

    /** Tag badges of a readable entry, each linking to its category filtered by the tag (ADR-035). */
    private static List<TagBadgeViewModel> tagBadges(final CatalogArea area,
                                                     final List<CatalogDetailResult.TagRef> tags) {
        return tags.stream().map(tag -> new TagBadgeViewModel(tag.path(), UriComponentsBuilder
                .fromPath(area.canonicalPath()).queryParam("tag", tag.slug()).encode().toUriString())).toList();
    }

    public DetailViewModel toDetailViewModel(
            final CatalogDetailResult.PublicReferenceEntry pubRef,
            final Authentication authentication) {
        boolean signedIn = isSignedIn(authentication);
        Publication publication = pubRef.entry() instanceof Publication p ? p : null;
        List<PublicationContentTile> tiles = pubRef.contentCounts().stream()
                .filter(c -> c.count() > 0)
                .map(c -> {
                    String href = null;
                    String ariaLabel = null;
                    if (signedIn && publication != null) {
                        href = UriComponentsBuilder.fromPath(c.area().canonicalPath())
                                .queryParam("publication", publication.id().toString())
                                .encode()
                                .toUriString();
                        ariaLabel = "Browse " + c.area().displayName() + " in " + publication.name();
                    }
                    return new PublicationContentTile(c.area(), c.count(), href, ariaLabel);
                })
                .toList();
        List<PublicationDeckGroupViewModel> deckGroups = toPublicationDeckGroups(pubRef.deckContributions());
        return buildDetailViewModel(
                toNavContext(pubRef.area(), authentication),
                pubRef.descriptor(),
                pubRef.entry(),
                pubRef.canonicalSlug(),
                pubRef.cosmLabels(),
                pubRef.embeddedReferences(),
                List.of())
                .withContentTiles(tiles)
                .withThumbnail(publication != null ? toThumbnail(publication) : null)
                .withDeckGroups(deckGroups)
                .withTags(tagBadges(pubRef.area(), pubRef.tags()))
                .withEditUrl(editUrl(pubRef.area(), pubRef.entry().id(), authentication));
    }

    public TeaserViewModel toTeaserViewModel(
            final CatalogDetailResult.RestrictedTeaser teaserResult,
            final Authentication authentication) {
        List<PublicationCard> products = toRequiredProductTiles(teaserResult.requiredProducts());
        return new TeaserViewModel(
                toNavContext(teaserResult.area(), authentication),
                teaserResult.area(),
                teaserResult.teaser().name(),
                products,
                editUrl(teaserResult.area(), teaserResult.teaser().id(), authentication));
    }

    public TeaserViewModel toTeaserViewModel(
            final CatalogDetailResult.ReferenceTeaser teaserResult,
            final Authentication authentication) {
        List<PublicationCard> products = toRequiredProductTiles(teaserResult.requiredProducts());
        return new TeaserViewModel(
                toNavContext(teaserResult.area(), authentication),
                teaserResult.area(),
                teaserResult.name(),
                products,
                editUrl(teaserResult.area(), teaserResult.id(), authentication));
    }

    /**
     * Builds the page of a file-based article (ADR-045); its text is censored through the current user's censor like
     * every catalog text.
     *
     * @param article        the article
     * @param languages      the languages of the article for the language selection
     * @param requested      the language that the reader asked for
     * @param authentication the current authentication
     * @return the article page model; it carries a note if the article has no variant in the requested language
     */
    public ArticleViewModel toArticleViewModel(final Article article, final List<ArticleLanguage> languages,
            final Locale requested, final Authentication authentication) {
        String notice = ArticleLanguage.differs(article.language(), requested)
                ? "This article is not available in " + requested.getDisplayLanguage(Locale.ENGLISH)
                        + ". It is shown in " + article.language().getDisplayLanguage(Locale.ENGLISH) + " instead."
                : null;
        return new ArticleViewModel(toNavContext(null, authentication), article.title(),
                new SanitizedHtml(censorFactory.create().apply(article.text())), languages, notice,
                article.language().toLanguageTag());
    }

    public NotFoundViewModel toNotFoundViewModel(
            final CatalogArea activeArea,
            final String title,
            final String message,
            final Authentication authentication) {
        return new NotFoundViewModel(toNavContext(activeArea, authentication), title, message);
    }

    @SuppressWarnings("unchecked")
    private DetailViewModel buildDetailViewModel(
            final NavContextViewModel nav,
            final CatalogCategoryDescriptor<? extends CatalogEntry> rawDescriptor,
            final CatalogEntry entry,
            final String canonicalSlug,
            final Map<String, String> cosmLabels,
            final Map<String, List<LinkedEntryRef>> embeddedReferences,
            final List<PublicationLinkViewModel> publications) {
        CatalogCategoryDescriptor<CatalogEntry> descriptor =
                (CatalogCategoryDescriptor<CatalogEntry>) rawDescriptor;
        CatalogArea area = descriptor.area();
        Censor censor = censorFactory.create();

        String clearanceSymbol = entry.clearance().map(ClearanceLevel::getSymbol).orElse(null);
        String clearanceName = entry.clearance()
                .map(c -> EntityType.toDisplayName(c.getFullName()))
                .orElse(null);
        List<CosmBadgeViewModel> cosms = entry.cosmSlugs().stream()
                .sorted()
                .map(slug -> CosmBadgeViewModel.of(slug, cosmLabels.get(slug)))
                .toList();

        DetailHeader header = new DetailHeader(
                entry.name(),
                area.detailPath(canonicalSlug),
                clearanceSymbol,
                clearanceName,
                cosms);

        List<AttributeGroupViewModel> attributeGroups = new ArrayList<>();
        List<RenderedProseSection> proseSections = new ArrayList<>();
        List<GallerySectionViewModel> gallerySections = new ArrayList<>();

        for (DetailSectionDescriptor<CatalogEntry> section : descriptor.detailSections()) {
            switch (section) {
                case Attributes<CatalogEntry> attrs -> {
                    List<AttributeItem> items = new ArrayList<>();
                    for (AttributeField<CatalogEntry> field : attrs.fields()) {
                        String raw = field.valueExtractor().apply(entry);
                        if (raw != null && !raw.isBlank()) {
                            if (field.renderAsMarkup()) {
                                SanitizedHtml rendered = new SanitizedHtml(censor.apply(raw));
                                if (!rendered.isEmpty()) {
                                    items.add(new AttributeItem(field.label(), "", rendered));
                                }
                            } else if (field.renderAsLink() && isExternalUrl(raw.trim())) {
                                items.add(new AttributeItem(field.label(), raw.trim(), null, raw.trim()));
                            } else {
                                items.add(new AttributeItem(field.label(), raw.trim(), null));
                            }
                        }
                    }
                    if (!items.isEmpty()) {
                        attributeGroups.add(new AttributeGroupViewModel(attrs.title(), List.copyOf(items)));
                    }
                }
                case Prose<CatalogEntry> prose -> {
                    String raw = prose.rawMarkupExtractor().apply(entry);
                    if (raw != null && !raw.isBlank()) {
                        SanitizedHtml rendered = new SanitizedHtml(censor.apply(raw));
                        if (!rendered.isEmpty()) {
                            proseSections.add(new RenderedProseSection(prose.title(), rendered));
                        }
                    }
                }
                case ProseMap<CatalogEntry> proseMap -> {
                    Map<String, String> entries = proseMap.rawMarkupMapExtractor().apply(entry);
                    if (entries != null && !entries.isEmpty()) {
                        for (Map.Entry<String, String> item : entries.entrySet()) {
                            if (item.getValue() != null && !item.getValue().isBlank()) {
                                SanitizedHtml rendered = new SanitizedHtml(censor.apply(item.getValue()));
                                if (!rendered.isEmpty()) {
                                    proseSections.add(new RenderedProseSection(
                                            proseMap.title() + ": " + item.getKey(), rendered));
                                }
                            }
                        }
                    }
                }
                case DetailSectionDescriptor.EmbeddedReferences<CatalogEntry> ignored -> {
                    // Rendered from resolved embeddedReferences map.
                }
                case DetailSectionDescriptor.ImageGallery<CatalogEntry> gallery -> {
                    List<DetailSectionDescriptor.GalleryImage> images = gallery.imagesExtractor().apply(entry);
                    if (images != null && !images.isEmpty()) {
                        List<GalleryImageViewModel> imageViewModels = images.stream()
                                .map(img -> new GalleryImageViewModel(img.url(), img.caption(), img.sourceLabel()))
                                .toList();
                        gallerySections.add(new GallerySectionViewModel(gallery.title(), imageViewModels));
                    }
                }
            }
        }

        Map<String, List<LinkedEntryViewModel>> embeddedGroups = new LinkedHashMap<>();
        embeddedReferences.forEach((title, refs) -> {
            List<LinkedEntryViewModel> links = refs.stream()
                    .map(r -> new LinkedEntryViewModel(r.name(), r.detailPath(), r.targetArea()))
                    .toList();
            if (!links.isEmpty()) {
                embeddedGroups.put(title, links);
            }
        });

        return new DetailViewModel(
                nav,
                area,
                header,
                List.copyOf(attributeGroups),
                List.copyOf(proseSections),
                Map.copyOf(embeddedGroups),
                publications)
                .withGallerySections(List.copyOf(gallerySections));
    }

    private List<PublicationLinkViewModel> mapPublications(
            final Set<String> codexIds,
            final List<Publication> resolvedPublications) {
        Map<String, Publication> byCodexId = new LinkedHashMap<>();
        for (Publication pub : resolvedPublications) {
            byCodexId.put(pub.codexId(), pub);
        }
        return codexIds.stream()
                .sorted()
                .map(codexId -> {
                    Publication pub = byCodexId.get(codexId);
                    if (pub != null) {
                        return new PublicationLinkViewModel(
                                codexId,
                                pub.name(),
                                CatalogArea.PUBLICATION.detailPath(pub.slug()),
                                pub.productUrl());
                    }
                    return new PublicationLinkViewModel(
                            codexId,
                            EntityType.toDisplayName(codexId),
                            null,
                            null);
                })
                .toList();
    }

    /**
     * Builds the tiles of the publication overview; the "owned" marker is only set for signed-in callers, based on
     * their effective ownership from {@link CallerProductsPort}.
     */
    private List<PublicationCard> toPublicationCards(
            final CatalogArea area,
            final List<ResolvedEntry> entries,
            final Authentication authentication) {
        if (area != CatalogArea.PUBLICATION) {
            return List.of();
        }
        OwnedProducts owned = isSignedIn(authentication) && callerProducts != null
                ? callerProducts.current()
                : null;
        return entries.stream()
                .filter(resolved -> resolved.entry() instanceof Publication)
                .map(resolved -> {
                    Publication pub = (Publication) resolved.entry();
                    return toPublicationCard(
                            pub,
                            area.detailPath(resolved.canonicalSlug()),
                            owned != null && owned.codexIds().contains(pub.codexId()));
                })
                .toList();
    }

    /**
     * Builds the publication tiles of a purchase teaser; required products without a catalog publication get a tile
     * without link, publisher and store button.
     */
    private List<PublicationCard> toRequiredProductTiles(final List<RequiredProductRef> requiredProducts) {
        return requiredProducts.stream()
                .map(req -> req.publication()
                        .map(pub -> toPublicationCard(pub, CatalogArea.PUBLICATION.detailPath(pub.slug()), false))
                        .orElseGet(() -> new PublicationCard(
                                req.codexId(),
                                EntityType.toDisplayName(req.codexId()),
                                null,
                                null,
                                null,
                                null,
                                null,
                                false,
                                false)))
                .toList();
    }

    private PublicationCard toPublicationCard(final Publication pub, final String detailPath, final boolean owned) {
        boolean thirdParty = pub.thirdParty() != null && !pub.thirdParty().isBlank();
        return new PublicationCard(
                pub.codexId(),
                pub.name(),
                detailPath,
                thirdParty ? pub.thirdParty() : "Ulisses Spiele",
                pub.coverURL(),
                pub.productUrl(),
                toThumbnail(pub),
                thirdParty,
                owned);
    }

    /** Only absolute http(s) URLs become links, so no {@code javascript:} or relative target can be injected. */
    private static boolean isExternalUrl(final String value) {
        String lower = value.toLowerCase(Locale.ROOT);
        return lower.startsWith("https://") || lower.startsWith("http://");
    }

    private static PublicationThumbnailViewModel toThumbnail(final Publication pub) {
        String coverUrl = pub.coverURL();
        return coverUrl != null ? new PublicationThumbnailViewModel(coverUrl, null) : null;
    }

    private static List<PublicationDeckGroupViewModel> toPublicationDeckGroups(
            final List<PublicationDeckContribution> contributions) {
        if (contributions.isEmpty()) {
            return List.of();
        }
        Map<DeckType, List<PublicationDeckLinkViewModel>> byType = new LinkedHashMap<>();
        for (PublicationDeckContribution contribution : contributions) {
            byType.computeIfAbsent(contribution.type(), ignored -> new ArrayList<>())
                    .add(new PublicationDeckLinkViewModel(
                            contribution.deckSlug(),
                            contribution.deckName(),
                            CatalogArea.DECK.detailPath(contribution.deckSlug()),
                            contribution.cardCount()));
        }
        List<PublicationDeckGroupViewModel> groups = new ArrayList<>();
        for (DeckType type : DeckType.values()) {
            List<PublicationDeckLinkViewModel> decks = byType.get(type);
            if (decks != null) {
                groups.add(new PublicationDeckGroupViewModel(type.getDisplayName(), List.copyOf(decks)));
            }
        }
        return List.copyOf(groups);
    }

    private ColumnHeaderViewModel toColumnHeader(
            final String basePath,
            final ColumnDescriptor<CatalogEntry> col,
            final CatalogFilterCriteria criteria) {
        if (!col.sortable()) {
            return new ColumnHeaderViewModel(col.key(), col.header(), false, false, true, "");
        }
        boolean active = col.key().equalsIgnoreCase(criteria.sortKey());
        SortDirection nextDir = active ? criteria.direction().toggled() : SortDirection.ASC;
        String sortUrl = buildSortUrl(basePath, criteria, col.key(), nextDir);
        return new ColumnHeaderViewModel(
                col.key(),
                col.header(),
                true,
                active,
                criteria.direction() == SortDirection.ASC,
                sortUrl);
    }

    private String buildSortUrl(
            final String basePath,
            final CatalogFilterCriteria criteria,
            final String nextSortKey,
            final SortDirection nextDir) {
        return buildCategoryUrl(
                basePath,
                criteria,
                toPublicationParam(criteria.publication()),
                nextSortKey,
                nextDir);
    }

    private String buildCategoryUrl(
            final String basePath,
            final CatalogFilterCriteria criteria,
            final String publicationParam,
            final String sortKey,
            final SortDirection dir) {
        return categoryUrlBuilder(basePath, criteria, publicationParam, sortKey, dir).encode().toUriString();
    }

    /**
     * Builds the URL of a table state without {@code page} and {@code size}: sorting, filtering, and searching
     * return to the first page and keep the page size of the session.
     */
    private UriComponentsBuilder categoryUrlBuilder(
            final String basePath,
            final CatalogFilterCriteria criteria,
            final String publicationParam,
            final String sortKey,
            final SortDirection dir) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(basePath);
        if (!criteria.query().isEmpty()) {
            builder.queryParam("q", criteria.query());
        }
        for (String cosm : criteria.cosms()) {
            builder.queryParam("cosm", cosm);
        }
        for (String tag : criteria.tags()) {
            builder.queryParam("tag", tag);
        }
        criteria.groupings().forEach((dim, vals) -> {
            for (String v : vals) {
                builder.queryParam(dim.getQueryParam(), v);
            }
        });
        if (publicationParam != null) {
            builder.queryParam("publication", publicationParam);
        }
        builder.queryParam("sort", sortKey);
        builder.queryParam("dir", dir.paramValue());
        return builder;
    }

    private static String toPublicationParam(final PublicationFilter filter) {
        return switch (filter) {
            case PublicationFilter.None ignored -> null;
            case PublicationFilter.ByUuid byUuid -> byUuid.publicationId().toString();
            case PublicationFilter.Invalid ignored -> "";
        };
    }

    private TableRowViewModel toTableRow(
            final CatalogArea area,
            final CatalogCategoryDescriptor<CatalogEntry> descriptor,
            final ResolvedEntry resolved,
            final Map<String, String> cosmLabels,
            final Censor censor) {
        String detailPath = area.detailPath(resolved.canonicalSlug());
        CatalogEntry entry = resolved.entry();
        List<TableCellViewModel> cells = descriptor.columns().stream()
                .map(col -> toCell(col, entry, detailPath, cosmLabels, censor))
                .toList();
        return new TableRowViewModel(detailPath, cells);
    }

    private TableCellViewModel toCell(
            final ColumnDescriptor<CatalogEntry> col,
            final CatalogEntry entry,
            final String detailPath,
            final Map<String, String> cosmLabels,
            final Censor censor) {
        String text = col.textExtractor().apply(entry);
        return switch (col.kind()) {
            case PRIMARY_LINK -> new TableCellViewModel(CellKind.PRIMARY_LINK, text, detailPath, List.of(), null);
            case MARKUP -> new TableCellViewModel(CellKind.MARKUP, "", "", List.of(),
                    new SanitizedHtml(censor.apply(text)));
            case EXTERNAL_LINK -> new TableCellViewModel(CellKind.EXTERNAL_LINK,
                    text.isEmpty() ? "" : "Store", text, List.of(), null);
            case DOWNLOAD_LINK -> new TableCellViewModel(CellKind.DOWNLOAD_LINK,
                    text.isEmpty() ? "" : "Download", text, List.of(), null);
            case COSM_BADGES -> {
                List<CosmBadgeViewModel> badges = col.listExtractor().apply(entry).stream()
                        .map(slug -> CosmBadgeViewModel.of(slug, cosmLabels.get(slug)))
                        .toList();
                yield new TableCellViewModel(CellKind.COSM_BADGES, text, "", badges, null);
            }
            default -> new TableCellViewModel(col.kind(), text, "", List.of(), null);
        };
    }
}
