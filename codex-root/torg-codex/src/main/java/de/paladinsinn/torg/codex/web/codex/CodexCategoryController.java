/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import io.micrometer.core.annotation.Timed;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Reader UI controller of the catalog category lists and their htmx table updates (FR-002–FR-005, FR-016, ADR-021,
 * ADR-022).
 *
 * <p>The handler carries no mapping annotation: {@link CatalogRouteRegistrar} registers {@code /<slug>} for every
 * slug and alias of {@link CatalogArea}, so only known categories reach it and the metric route stays a bounded,
 * readable template such as {@code /spells}.</p>
 */
@Controller
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class CodexCategoryController {

    private final CatalogBrowseQuery browseQuery;
    private final CodexViewMapper viewMapper;

    /**
     * Lists a catalog category, or answers the htmx table update.
     *
     * @param queryParams    filter, sort, search, and page parameters
     * @param authentication caller
     * @param request        routed request ({@code /<slug-or-alias>})
     * @param response       response
     * @param model          view model
     * @return the view name or the redirect of an alias path
     */
    @Timed(value = "torg.codex.web.page", extraTags = {"page", "category"})
    public String browseCategory(
            @RequestParam final MultiValueMap<String, String> queryParams,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        String categorySegment = CatalogPages.categorySegment(request);
        CatalogArea area = CatalogArea.fromPathSegment(categorySegment).orElseThrow();
        if (area.isAliasPath(categorySegment)) {
            String redirectTarget = UriComponentsBuilder.fromPath(area.canonicalPath())
                    .queryParams(queryParams)
                    .encode()
                    .toUriString();
            return "redirect:" + redirectTarget;
        }

        CatalogFilterCriteria criteria = CatalogPages.parseCriteria(area, queryParams);
        log.atDebug()
                .addKeyValue("catalogArea", area.slug())
                .addKeyValue("sortKey", criteria.sortKey())
                .log("Browsing catalog category");

        CatalogBrowseResult result = browseQuery.browse(area, criteria);
        model.addAttribute("model", viewMapper.toTableViewModel(result, authentication,
                CatalogPaging.resolve(queryParams, request)));

        response.setHeader(HttpHeaders.VARY, "HX-Request");
        response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");

        if (CatalogPages.isPartialResultsRequest(request)) {
            // The results plus the out-of-band count badge of the filter panel.
            //noinspection SpringMVCViewInspection
            return "codex/fragments/categoryResultsPartial";
        }
        //noinspection SpringMVCViewInspection
        return "codex/pages/category";
    }
}
