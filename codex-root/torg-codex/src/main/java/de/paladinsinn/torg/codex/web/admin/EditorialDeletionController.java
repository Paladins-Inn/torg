/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.api.admin.EditorialApiErrors;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.View;

import java.util.UUID;

/**
 * Deletes a record of the editorial catalog (ADR-025) after a confirmation page, which works without JavaScript. Only
 * factions can be deleted; the shared rules of {@link EditorialCatalog} refuse every other category and every record
 * outside the scope of the editor.
 */
@Controller
@RequestMapping(EditorialActionPages.BASE + "{area}/{id}/delete")
@RequiredArgsConstructor
class EditorialDeletionController {
    private static final String VIEW = "admin/pages/catalogDelete";
    private final EditorialCatalog catalog;
    private final EditorialActionPages pages;

    /** Asks for the confirmation. */
    @GetMapping
    String confirm(@PathVariable final String area, @PathVariable final UUID id, final Model model,
                   final HttpServletRequest request, final HttpServletResponse response) {
        return show(area, id, null, model, request, response);
    }

    /** Deletes the record if it is unchanged since the confirmation page, and leads to the list of the category. */
    @PostMapping
    String delete(@PathVariable final String area, @PathVariable final UUID id, @RequestParam final long revision,
                  final Model model, final HttpServletRequest request, final HttpServletResponse response) {
        try {
            catalog.delete(area, id, revision);
            request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
            return "redirect:" + EditorialActionPages.BASE + area;
        } catch (EditorialCatalogException failure) {
            if (!EditorialActionPages.explainable(failure)) {
                return pages.failed(failure, model, request, response);
            }
            response.setStatus(EditorialApiErrors.status(failure.reason()).value());
            return show(area, id, failure.getMessage(), model, request, response);
        }
    }

    private String show(final String area, final UUID id, final String message, final Model model,
                        final HttpServletRequest request, final HttpServletResponse response) {
        try {
            var record = catalog.read(area, id);
            String name = record.summary().name();
            model.addAttribute(EditorialActionPages.MODEL, new EditorialViews.DeletePage(
                    pages.chrome("Delete " + name, area, request), area, EditorialActionPages.label(area), id, name,
                    record.revision(), message));
            return VIEW;
        } catch (EditorialCatalogException failure) {
            return pages.failed(failure, model, request, response);
        }
    }
}
