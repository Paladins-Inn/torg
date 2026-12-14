/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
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
import org.springframework.web.bind.annotation.PathVariable;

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

    private final CatalogBrowseQuery browseQuery;
    private final CodexViewMapper viewMapper;

    /**
     * Routed entry point: resolves the category from the request path.
     *
     * @param identifier     slug or id of the entry
     * @param authentication caller
     * @param request        routed request ({@code /<slug-or-alias>/<identifier>})
     * @param response       response
     * @param model          view model
     * @return the view name or the redirect of an alias path
     */
    @Timed(value = "torg.codex.web.page", extraTags = {"page", "detail"})
    public String viewEntryDetail(
            @PathVariable("identifier") final String identifier,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        return viewEntryDetail(CatalogPages.categorySegment(request), identifier, authentication, response, model);
    }

    /**
     * Renders an entry of a known category.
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

        response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");
        CatalogDetailResult result = browseQuery.findDetail(area, identifier);

        return switch (result) {
            case CatalogDetailResult.GrantedProductEntry granted -> {
                model.addAttribute("model", viewMapper.toDetailViewModel(granted, authentication));
                yield "codex/pages/detail";
            }
            case CatalogDetailResult.PublicReferenceEntry pubRef -> {
                model.addAttribute("model", viewMapper.toDetailViewModel(pubRef, authentication));
                yield "codex/pages/detail";
            }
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
}
