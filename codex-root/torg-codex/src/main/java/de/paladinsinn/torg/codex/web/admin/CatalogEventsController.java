/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.CatalogRepeatCommand;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.View;

/**
 * Sends all factions and cosms to the other systems again (ADR-003, ADR-025): a page that explains the action, and a
 * CSRF-protected form post. Chief editors and administrators may use it; the use case checks this again.
 */
@Controller
@RequestMapping(CatalogEventsController.PATH)
@RequiredArgsConstructor
public class CatalogEventsController {
    /** The path of the page. */
    public static final String PATH = "/admin/catalog-events";
    private final CatalogRepeatCommand repeats;
    private final EditorialChrome chromes;
    private final EditorialActionPages pages;

    /** Explains the action. */
    @GetMapping
    String show(final Model model, final HttpServletRequest request) {
        model.addAttribute(EditorialActionPages.MODEL, chromes.of("Factions and cosms for other systems", request));
        return "admin/pages/catalogEvents";
    }

    /** Sends the events again; the toast confirms it on the page. */
    @PostMapping
    String repeat(final Model model, final HttpServletRequest request, final HttpServletResponse response) {
        try {
            repeats.repeatAll();
            request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
            return "redirect:" + PATH;
        } catch (EditorialCatalogException failure) {
            return pages.failed(failure, model, request, response);
        }
    }
}
