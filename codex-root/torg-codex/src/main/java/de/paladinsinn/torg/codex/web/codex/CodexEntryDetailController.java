/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import de.paladinsinn.torg.codex.web.codex.model.CatalogPageRequest;
import de.paladinsinn.torg.codex.web.codex.model.DetailViewModel;
import de.paladinsinn.torg.codex.web.codex.model.TableViewModel;
import io.micrometer.core.annotation.Timed;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Optional;
import java.util.UUID;

/**
 * Reader UI controller of single catalog entries: granted detail, restricted teaser or not-found page (FR-002–FR-005,
 * ADR-019, ADR-022).
 *
 * <p>{@link CatalogRouteRegistrar} registers {@code /<slug>/{identifier}} for every slug and alias of
 * {@link CatalogArea}; the metric route is a bounded template such as {@code /spells/{identifier}}.</p>
 */
@Controller
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class CodexEntryDetailController {

    private static final String DETAIL_VIEW = "codex/pages/detail";

    private final CatalogBrowseQuery browseQuery;
    private final CodexViewMapper viewMapper;

    /**
     * Routed entry point: resolves the category from the request path. The detail page of a list area (spell list,
     * miracle list, power list, or perk group) shows its members in the category table of the member area; its
     * filter, sort, and page state stays on the detail URL, and htmx table updates get only the results fragment
     * (ADR-021).
     *
     * @param identifier     slug or id of the entry
     * @param queryParams    filter, sort, search, and page parameters of a member table
     * @param authentication caller
     * @param request        routed request ({@code /<slug-or-alias>/<identifier>})
     * @param response       response
     * @param model          view model
     * @return the view name or the redirect of an alias path
     */
    @Timed(value = "torg.codex.web.page", extraTags = {"page", "detail"})
    // java:S6856: CatalogRouteRegistrar maps this handler at runtime to /<slug>/{identifier}, so the template variable
    // exists although no mapping annotation names it.
    @SuppressWarnings("java:S6856")
    public String viewEntryDetail(
            @PathVariable("identifier") final String identifier,
            @RequestParam final MultiValueMap<String, String> queryParams,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        String categorySegment = CatalogPages.categorySegment(request);
        CatalogArea area = CatalogArea.fromPathSegment(categorySegment).orElseThrow();
        if (area.isAliasPath(categorySegment)) {
            return "redirect:" + UriComponentsBuilder.fromPath(area.detailPath(identifier))
                    .queryParams(queryParams)
                    .encode()
                    .toUriString();
        }
        return render(area, identifier, queryParams, authentication, request, response, model);
    }

    /**
     * Renders an entry of a known category without a member table state.
     *
     * @param categorySegment registered slug or alias of the category
     * @param identifier      slug or id of the entry
     * @param authentication  caller
     * @param response        response
     * @param model           view model
     * @return the view name or the redirect of an alias path
     */
    public String viewEntryDetail(
            final String categorySegment,
            final String identifier,
            final Authentication authentication,
            final HttpServletResponse response,
            final Model model) {
        CatalogArea area = CatalogArea.fromPathSegment(categorySegment).orElseThrow();
        if (area.isAliasPath(categorySegment)) {
            return "redirect:" + area.detailPath(identifier);
        }
        return render(area, identifier, new LinkedMultiValueMap<>(), authentication, null, response, model);
    }

    private String render(
            final CatalogArea area,
            final String identifier,
            final MultiValueMap<String, String> queryParams,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");
        if (area.memberArea().isPresent()) {
            response.setHeader(HttpHeaders.VARY, "HX-Request");
        }
        // Every request of a list detail page, also each htmx table update, counts as one view of the list.
        CatalogDetailResult result = browseQuery.findDetail(area, identifier);

        return switch (result) {
            case CatalogDetailResult.GrantedProductEntry granted -> renderEntry(
                    viewMapper.toDetailViewModel(granted, authentication), granted.entry().id(),
                    granted.canonicalSlug(), queryParams, authentication, request, model);
            case CatalogDetailResult.PublicReferenceEntry pubRef -> renderEntry(
                    viewMapper.toDetailViewModel(pubRef, authentication), pubRef.entry().id(),
                    pubRef.canonicalSlug(), queryParams, authentication, request, model);
            case CatalogDetailResult.RestrictedTeaser teaser -> {
                log.atInfo()
                        .addKeyValue("catalogArea", area.slug())
                        .addKeyValue("entrySlug", teaser.teaser().name())
                        .addKeyValue("outcome", "teaser")
                        .log("Restricted codex entry teaser served");
                response.setStatus(HttpStatus.FORBIDDEN.value());
                model.addAttribute("model", viewMapper.toTeaserViewModel(teaser, authentication));
                yield "codex/pages/teaser";
            }
            case CatalogDetailResult.ReferenceTeaser referenceTeaser -> {
                log.atInfo()
                        .addKeyValue("catalogArea", area.slug())
                        .addKeyValue("entrySlug", referenceTeaser.name())
                        .addKeyValue("outcome", "teaser")
                        .log("Restricted codex entry teaser served");
                response.setStatus(HttpStatus.FORBIDDEN.value());
                model.addAttribute("model", viewMapper.toTeaserViewModel(referenceTeaser, authentication));
                yield "codex/pages/teaser";
            }
            case CatalogDetailResult.Absent ignored -> {
                log.atInfo()
                        .addKeyValue("catalogArea", area.slug())
                        .addKeyValue("outcome", "not-found")
                        .log("Catalog entry not found");
                yield CatalogPages.renderNotFound(viewMapper, area, authentication, response, model,
                        "Entry Not Found",
                        "The requested " + area.singularName().toLowerCase() + " could not be found.");
            }
        };
    }

    /**
     * Renders a readable entry. A list entry gets the table of its members, read through
     * {@link CatalogBrowseQuery#browseMembers}; an htmx update of that table gets only the results fragment.
     */
    private String renderEntry(
            final DetailViewModel detail,
            final UUID entryId,
            final String canonicalSlug,
            final MultiValueMap<String, String> queryParams,
            final Authentication authentication,
            final HttpServletRequest request,
            final Model model) {
        CatalogArea area = detail.area();
        Optional<CatalogBrowseResult> members = area.memberArea().flatMap(memberArea -> browseQuery.browseMembers(
                area, entryId.toString(), CatalogPages.parseCriteria(memberArea, queryParams)));
        if (members.isEmpty()) {
            model.addAttribute("model", detail);
            //noinspection SpringMVCViewInspection
            return DETAIL_VIEW;
        }
        log.atDebug()
                .addKeyValue("catalogArea", area.slug())
                .addKeyValue("sortKey", members.get().appliedCriteria().sortKey())
                .log("Browsing list members");
        CatalogPageRequest pageRequest = request != null
                ? CatalogPaging.resolve(queryParams, request)
                : CatalogPageRequest.DEFAULT;
        TableViewModel table = viewMapper.toTableViewModel(members.get(), authentication, pageRequest,
                area.detailPath(canonicalSlug));
        if (request != null && CatalogPages.isPartialResultsRequest(request)) {
            model.addAttribute("model", table);
            //noinspection SpringMVCViewInspection
            return "codex/fragments/categoryResultsPartial";
        }
        model.addAttribute("model", detail.withMembers(table));
        //noinspection SpringMVCViewInspection
        return DETAIL_VIEW;
    }
}
