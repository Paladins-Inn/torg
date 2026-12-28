/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.web.admin.SystemInformationAdminController;
import de.paladinsinn.torg.cen.web.editor.EditorArticleController;
import de.paladinsinn.torg.cen.web.editor.EditorWorkListController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Objects;

/**
 * Shows a page of the readers that does not exist, for example an unknown faction or an article that is not released,
 * in the frame of the site with the status of the exception (ADR-065). It applies to the pages of the readers, of the
 * editors, and of the administrators.
 */
@ControllerAdvice(assignableTypes = {NewsController.class, CategoryController.class, InfoArticleController.class,
    EditorWorkListController.class, EditorArticleController.class, SystemInformationAdminController.class})
public class NotFoundAdvice {
    /** The template of the page. */
    static final String VIEW = "cen/pages/notFound";

    private final CenFrames frames;

    /**
     * @param frames the page frames.
     */
    public NotFoundAdvice(final CenFrames frames) {
        this.frames = Objects.requireNonNull(frames, "frames");
    }

    /**
     * @param exception the exception with the status, for example 404.
     * @param locale    the language of the reader.
     * @param request   the request.
     * @param response  the response.
     * @param model     the model.
     * @return the template of the page.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public String notFound(final ResponseStatusException exception, final Locale locale,
                           final HttpServletRequest request, final HttpServletResponse response, final Model model) {
        response.setStatus(exception.getStatusCode().value());
        var frame = frames.frame(request, locale, null, frames.knownOrNull(request.getParameter(CenFrames.FACTION)));
        model.addAttribute("page", new NotFoundPage(frame.withTitle(frame.t().text("not-found.title"))));
        return VIEW;
    }
}
