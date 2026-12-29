/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.api.admin.EditorialApiErrors;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

/**
 * The parts that the pages of single actions on a record share: the images ({@link EditorialImageController}) and the
 * deletion ({@link EditorialDeletionController}). A failure without a page of its own shows the same page as in the
 * editor and never echoes a draft.
 */
@Component
@RequiredArgsConstructor
class EditorialActionPages {
    /** The model attribute of every admin page. */
    static final String MODEL = "page";
    /** The path of the catalog of the editors. */
    static final String BASE = "/admin/catalog/";
    private final EditorialChrome chromes;

    /**
     * @param title   page title without the administration suffix
     * @param area    category path segment
     * @param request current request
     * @return the page chrome within the category
     */
    EditorialViews.Chrome chrome(final String title, final String area, final HttpServletRequest request) {
        return chromes.of(title, area, request);
    }

    /**
     * @param area category path segment
     * @return the display name of the category
     */
    static String label(final String area) {
        return CatalogArea.fromPathSegment(area).map(CatalogArea::displayName).orElse(area);
    }

    /** Whether the record is still there for the caller, so that a page of the record can explain the failure. */
    static boolean explainable(final EditorialCatalogException failure) {
        return switch (failure.reason()) {
            case STALE, INVALID, CONFLICT -> true;
            case NOT_FOUND, DENIED, UNAVAILABLE -> false;
        };
    }

    /** Shows the page of a failure that hides the record. */
    String failed(final EditorialCatalogException failure, final Model model, final HttpServletRequest request,
                  final HttpServletResponse response) {
        response.setStatus(EditorialApiErrors.status(failure.reason()).value());
        return switch (failure.reason()) {
            case DENIED -> page("Not allowed", "admin/pages/catalogDenied", model, request);
            case UNAVAILABLE -> page("Temporarily unavailable", "admin/pages/catalogUnavailable", model, request);
            default -> page("Not found", "admin/pages/catalogNotFound", model, request);
        };
    }

    private String page(final String title, final String view, final Model model, final HttpServletRequest request) {
        model.addAttribute(MODEL, chromes.of(title, request));
        return view;
    }
}
