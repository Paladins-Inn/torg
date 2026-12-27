/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleSummary;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.cen.web.CenFrames;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The work list of the editors (ADR-065): the articles of one faction by state, filtered by state, kind, and notice.
 * A faction outside the scope of the editor answers like a missing one.
 */
@Controller
@RequiredArgsConstructor
public class EditorWorkListController {
    /** The path of the work list. */
    static final String PATH = "/editor";
    /** The template of the work list. */
    static final String VIEW = "cen/pages/editorWorkList";

    private final ArticleEditorQuery articles;
    private final EditorCallerFactory callers;
    private final CenFrames frames;
    private final EditorViews views;

    /**
     * The filter of the work list. An unknown value counts as no filter.
     *
     * @param state  the state, or {@code null} for all.
     * @param kind   the kind, or {@code null} for all.
     * @param notice whether only articles with a notice are shown.
     */
    record Filter(ArticleState state, SourceKind kind, boolean notice) {
        static Filter of(final String state, final String kind, final boolean notice) {
            Optional<ArticleState> knownState = Arrays.stream(ArticleState.values())
                    .filter(value -> value.name().equals(state)).findFirst();
            Optional<SourceKind> knownKind = Arrays.stream(SourceKind.values())
                    .filter(value -> value.area().equals(kind)).findFirst();
            return new Filter(knownState.orElse(null), knownKind.orElse(null), notice);
        }

        boolean accepts(final EditorArticleSummary article) {
            return (state == null || state == article.state()) && (kind == null || kind == article.kind())
                    && (!notice || article.notice() != null);
        }
    }

    /**
     * @param faction        the faction, or {@code null} for the first one of the editor.
     * @param state          the filter of the states, for example {@code DRAFT}.
     * @param kind           the filter of the kinds, for example {@code mission}.
     * @param notice         whether only articles with a notice are shown.
     * @param authentication the authentication of the editor.
     * @param locale         the language of the page.
     * @param request        the request.
     * @param model          the model.
     * @return the template of the work list.
     */
    @GetMapping(PATH)
    public String workList(@RequestParam(name = CenFrames.FACTION, required = false) final String faction,
                           @RequestParam(name = "state", required = false) final String state,
                           @RequestParam(name = "kind", required = false) final String kind,
                           @RequestParam(name = "notice", defaultValue = "false") final boolean notice,
                           final Authentication authentication, final Locale locale, final HttpServletRequest request,
                           final Model model) {
        EditorCaller caller = callers.from(authentication);
        List<String> editable = articles.editableFactions(caller);
        String chosen = faction == null ? editable.getFirst() : faction;
        if (!editable.contains(chosen)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        Filter filter = Filter.of(state, kind, notice);
        List<EditorArticleSummary> shown = articles.articles(caller, chosen).stream().filter(filter::accepts).toList();
        var frame = frames.frame(request, locale, null, chosen, false);
        model.addAttribute("page", views.workList(EditorFrame.of(
                frame.withTitle(frame.t().text("editor.work-list.title", frame.t().label(CenFrames.FACTION, chosen))),
                request), editable, filter, shown));
        return VIEW;
    }

    /**
     * Keeps the session of an editor alive who has unsaved text on an open page.
     *
     * @return an empty answer.
     */
    @GetMapping(PATH + "/session")
    public ResponseEntity<Void> session() {
        return ResponseEntity.noContent().build();
    }
}
