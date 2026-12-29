/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.cen.web.PageChoice;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.persistence.history.ChangeKind;
import de.paladinsinn.torg.core.persistence.history.FieldChange;
import de.paladinsinn.torg.core.persistence.history.ObjectRevision;
import de.paladinsinn.torg.core.persistence.history.RevisionPage;
import de.paladinsinn.torg.core.persistence.history.web.ChangesView;
import de.paladinsinn.torg.core.persistence.history.web.HistoryTexts;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

import java.util.Locale;
import java.util.UUID;

/**
 * The history of an article on its editing page (ADR-065, ADR-066): the revisions and the changed values as fragments. Only
 * an editor of the faction of the article gets them; every other request is answered like one for a missing article.
 */
@Controller
@RequestMapping("/editor/articles/{id}/history")
@RequiredArgsConstructor
public class EditorHistoryController {
    /** The id of the fragment on the page. */
    private static final String ID = "cen-article-history";
    private static final String MODEL = "view";

    private final ArticleHistoryQuery history;
    private final EditorCallerFactory callers;
    private final ChangeAuthors authors;
    private final MessageLocalizer texts;
    private final UserTime time;

    /**
     * @param id             the id of the article.
     * @param page           the page, starting at 1.
     * @param authentication the authentication of the editor.
     * @param request        the request; its parameter {@code size} selects the page size.
     * @param locale         the language of the page.
     * @return the revisions of the article, the latest first.
     */
    @GetMapping
    public ModelAndView revisions(@PathVariable("id") final UUID id,
                                  @RequestParam(name = "page", defaultValue = "1") final int page,
                                  final Authentication authentication, final HttpServletRequest request,
                                  final Locale locale) {
        int shown = Math.max(page, 1);
        PageChoice choice = PageChoice.of(request, PageSize.HISTORY);
        var found = history.revisions(callers.from(authentication), id, shown - 1, choice.size().limit())
                .orElseThrow(EditorHistoryController::notFound);
        RevisionPage revisions = new RevisionPage(found.content().stream().map(revision -> new ObjectRevision(
                revision.revision(), revision.created(), revision.actor(), ChangeKind.valueOf(revision.kind().name())))
                .toList(), found.total());
        return new ModelAndView(HistoryView.VIEW, MODEL, HistoryView.ofRevisions(ID, HistoryTexts.forLocale(locale),
                request.getContextPath() + EditorArticleController.path(id) + "/history", revisions, shown, choice.size(),
                choice.requested(), time::dateTime, actor -> authors.name(actor, authentication), revision -> true));
    }

    /**
     * @param id             the id of the article.
     * @param revision       the technical number of the revision.
     * @param authentication the authentication of the editor.
     * @param locale         the language of the page.
     * @return the values before and after the change.
     */
    @GetMapping("/{revision}/changes")
    public ModelAndView changes(@PathVariable("id") final UUID id, @PathVariable("revision") final long revision,
                                final Authentication authentication, final Locale locale) {
        var found = history.changes(callers.from(authentication), id, revision)
                .orElseThrow(EditorHistoryController::notFound);
        return new ModelAndView(ChangesView.VIEW, MODEL, ChangesView.of(HistoryTexts.forLocale(locale),
                found.previousKnown(), found.changes().stream().map(change -> new FieldChange(
                        ArticleChangeLabels.path(change), change.before(), change.after())).toList(),
                new ArticleChangeLabels(texts.forLocale(locale)), time::dateTime));
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
