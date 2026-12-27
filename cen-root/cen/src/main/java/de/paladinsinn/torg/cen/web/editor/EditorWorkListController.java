/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.WorkList;
import de.paladinsinn.torg.cen.domain.ArticleFilter;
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
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * The work list of the editors (ADR-065): the articles of one faction by state, filtered by state, kind, and notice,
 * in pages. The links of the page keep the filter.
 * A faction outside the scope of the editor answers like a missing one.
 */
@Controller
@RequiredArgsConstructor
public class EditorWorkListController {
    /** The path of the work list. */
    static final String PATH = "/editor";
    /** The query parameter of the page. */
    static final String PAGE = "page";
    /** The template of the work list. */
    static final String VIEW = "cen/pages/editorWorkList";

    private final ArticleEditorQuery articles;
    private final EditorCallerFactory callers;
    private final CenFrames frames;
    private final EditorViews views;

    /** The filter of the parameters; an unknown value counts as no filter. */
    private static ArticleFilter filter(final String faction, final String state, final String kind,
                                        final boolean notice) {
        return new ArticleFilter(faction,
                Arrays.stream(ArticleState.values()).filter(value -> value.name().equals(state)).findFirst().orElse(null),
                Arrays.stream(SourceKind.values()).filter(value -> value.area().equals(kind)).findFirst().orElse(null),
                notice);
    }

    /** The parameters of the filter for the links of the page. */
    private static Map<String, String> query(final ArticleFilter filter) {
        Map<String, String> query = new LinkedHashMap<>();
        query.put(CenFrames.FACTION, filter.faction());
        if (filter.state() != null) {
            query.put("state", filter.state().name());
        }
        if (filter.kind() != null) {
            query.put("kind", filter.kind().area());
        }
        if (filter.notice()) {
            query.put("notice", "true");
        }
        return query;
    }

    /** The page of the parameter; the first one for a value that is no number. */
    private static int number(final String page) {
        try {
            return Integer.parseInt(page);
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    /**
     * @param faction        the faction, or {@code null} for the first one of the editor.
     * @param state          the filter of the states, for example {@code DRAFT}.
     * @param kind           the filter of the kinds, for example {@code mission}.
     * @param notice         whether only articles with a notice are shown.
     * @param page           the page, starting at 1.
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
                           @RequestParam(name = PAGE, defaultValue = "1") final String page,
                           final Authentication authentication, final Locale locale, final HttpServletRequest request,
                           final Model model) {
        EditorCaller caller = callers.from(authentication);
        List<String> editable = articles.editableFactions(caller);
        String chosen = faction == null ? editable.getFirst() : faction;
        if (!editable.contains(chosen)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        ArticleFilter filter = filter(chosen, state, kind, notice);
        WorkList found = articles.articles(caller, filter, number(page));
        Map<String, String> query = query(filter);
        UriComponentsBuilder address = UriComponentsBuilder.fromPath(request.getContextPath() + PATH);
        query.forEach(address::queryParam);
        IntFunction<String> urlOf = number ->
                address.cloneBuilder().queryParam(PAGE, number).encode().build().toUriString();
        // The language bar keeps the filter and the page too.
        query.put(PAGE, String.valueOf(found.page()));
        var frame = frames.frame(request, locale, null, chosen, PATH, query);
        model.addAttribute("page", views.workList(EditorFrame.of(
                frame.withTitle(frame.t().text("editor.work-list.title", frame.t().label(CenFrames.FACTION, chosen))),
                request), editable, filter, found, urlOf));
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
