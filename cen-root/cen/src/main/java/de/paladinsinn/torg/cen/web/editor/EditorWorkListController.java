/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.WorkList;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.cen.web.CenFrames;
import de.paladinsinn.torg.cen.web.ListPager;
import de.paladinsinn.torg.cen.web.PageChoice;
import de.paladinsinn.torg.core.application.paging.PageSize;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

/**
 * The work list of the editors (ADR-065): the articles of one faction in a tab for the unpublished and one for the published
 * ones, filtered by state, kind, and notice, in pages. The links of the page keep the tab, the filter, and the page size.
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
     * @param authentication the authentication of the editor.
     * @param locale         the language of the page.
     * @param request        the request with the parameters of {@link WorkListQuery}.
     * @param model          the model.
     * @return the template of the work list.
     */
    @GetMapping(PATH)
    public String workList(final Authentication authentication, final Locale locale, final HttpServletRequest request,
                           final Model model) {
        EditorCaller caller = callers.from(authentication);
        List<String> editable = articles.editableFactions(caller);
        WorkListQuery wanted = WorkListQuery.of(request);
        String chosen = wanted.faction() == null ? editable.getFirst() : wanted.faction();
        if (!editable.contains(chosen)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        PageChoice choice = PageChoice.of(request, PageSize.LIST);
        WorkListQuery query = wanted.withFaction(chosen);
        WorkList found = articles.articles(caller, query.filter(), query.page(), choice.size().limit());
        // The language bar keeps the tab, the filter, the page size, and the page too.
        WorkListQuery shown = query.withPage(found.page());
        var frame = frames.frame(request, locale, null, chosen, PATH, shown.all());
        ListPager pager = ListPager.of(frame.ctx() + PATH, shown.parameters(), choice, found.page(), found.pages(),
                found.total());
        model.addAttribute("page", views.workList(EditorFrame.of(
                frame.withTitle(frame.t().text("editor.work-list.title", frame.t().label(CenFrames.FACTION, chosen))),
                request), editable, shown, found, pager));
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
