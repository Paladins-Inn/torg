/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.api.admin.EditorialApiErrors;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialDisplayNames;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.View;

import java.util.List;
import java.util.UUID;

/**
 * Admin browser page of editor display names (FR-017, FR-018): every editor sees and changes their own name, the chief
 * editor also every other active editor's. Changes are CSRF-protected form posts that redirect after success; a blank
 * or duplicate name re-renders the page with {@code 422} and a diagnostic under the affected input, a foreign rename
 * by a non-chief editor answers {@code 403}. All rules are shared with the admin API through
 * {@link EditorialDisplayNames}; issuers and subjects are never shown.
 */
@Controller
@RequiredArgsConstructor
public class EditorialDisplayNameController {
    private static final String PATH = "/admin/editors";
    private static final String MODEL = "page";
    private static final String VIEW = "admin/pages/editors";
    private static final String TITLE = "Display names";
    /** Field path of the display-name input; other diagnostics stay in the summary (FR-021). */
    private static final String FIELD = "displayName";
    private final EditorialDisplayNames names;
    private final EditorialChrome chromes;

    @GetMapping(PATH)
    public String editors(@RequestParam(required = false) String saved, Model model, HttpServletRequest request,
                          HttpServletResponse response) {
        try {
            var message = saved == null ? null
                    : new EditorialViews.Message("success", "The display name was saved.", List.of());
            model.addAttribute(MODEL, page(null, message, request));
            return VIEW;
        } catch (EditorialCatalogException failure) {
            return failure(failure, model, request, response);
        }
    }

    @PostMapping(PATH + "/{id}")
    public String rename(@PathVariable UUID id, @RequestParam(required = false) String displayName, Model model,
                         HttpServletRequest request, HttpServletResponse response) {
        try {
            names.rename(id, displayName);
            request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
            return "redirect:" + PATH + "?saved=1";
        } catch (EditorialCatalogException failure) {
            if (failure.reason() != EditorialCatalogException.Reason.INVALID) {
                return failure(failure, model, request, response);
            }
            try {
                String problem = failure.issues().stream().filter(issue -> FIELD.equals(issue.field()))
                        .map(EditorialCatalog.Issue::message).findFirst().orElse(null);
                model.addAttribute(MODEL, page(new Rejected(id, displayName, problem),
                        new EditorialViews.Message("danger", failure.getMessage(), List.of()), request));
            } catch (EditorialCatalogException lost) {
                return failure(lost, model, request, response);
            }
            response.setStatus(EditorialApiErrors.status(failure.reason()).value());
            return VIEW;
        }
    }

    /**
     * A rejected proposal shown again in its row.
     * @param editor renamed editor
     * @param proposal submitted name
     * @param problem field diagnostic
     */
    private record Rejected(UUID editor, String proposal, String problem) {
    }

    private EditorialViews.EditorsPage page(Rejected rejected, EditorialViews.Message message,
                                            HttpServletRequest request) {
        var editors = names.editors();
        var self = editors.stream().filter(EditorialDisplayNames.Editor::self).findFirst().orElseGet(names::current);
        var others = editors.stream().filter(editor -> !editor.self()).map(editor -> row(editor, rejected)).toList();
        return new EditorialViews.EditorsPage(chromes.of(TITLE, request), row(self, rejected), others, message);
    }

    private static EditorialViews.EditorRow row(EditorialDisplayNames.Editor editor, Rejected rejected) {
        boolean failed = rejected != null && rejected.editor().equals(editor.id());
        return new EditorialViews.EditorRow(editor.id(), editor.displayName(), editor.self(),
                failed ? (rejected.proposal() == null ? "" : rejected.proposal()) : editor.displayName(),
                failed ? rejected.problem() : null);
    }

    private String failure(EditorialCatalogException failure, Model model, HttpServletRequest request,
                           HttpServletResponse response) {
        response.setStatus(EditorialApiErrors.status(failure.reason()).value());
        return switch (failure.reason()) {
            case DENIED -> chrome("Not allowed", "admin/pages/catalogDenied", model, request);
            case UNAVAILABLE -> chrome("Temporarily unavailable", "admin/pages/catalogUnavailable", model, request);
            default -> chrome("Not found", "admin/pages/catalogNotFound", model, request);
        };
    }

    private String chrome(String title, String view, Model model, HttpServletRequest request) {
        model.addAttribute(MODEL, chromes.of(title, request));
        return view;
    }
}
