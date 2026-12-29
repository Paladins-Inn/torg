/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleDeletion;
import de.paladinsinn.torg.cen.application.port.in.ArticleDeletionCommand;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleSummary;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.cen.web.CenFrame;
import de.paladinsinn.torg.cen.web.CenFrames;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.application.message.UserToastRequested.Severity;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.content.message.UserToasts;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The deletion of articles from the work list (ADR-065), without JavaScript: the link of a row or the button of a selection opens
 * the question, and the answer deletes and leads back to the work list with its tab, filter, page size, and page. These parameters
 * are checked one by one ({@link WorkListQuery}); no request names an address to return to.
 *
 * <p>An article of another faction counts as a missing one. One request takes at most as many articles as the largest page of the
 * list holds. The images are deleted after the transaction of the articles.</p>
 */
@Controller
@RequiredArgsConstructor
public class EditorDeletionController {
    /** The path of the question. */
    static final String PATH = EditorWorkListController.PATH + "/delete";
    /** The path that deletes. */
    static final String CONFIRM = PATH + "/confirm";
    /** The parameter of the selected articles. */
    static final String ARTICLE = "article";
    /** The template of the question. */
    static final String VIEW = "cen/pages/editorDelete";

    private final ArticleEditorQuery articles;
    private final ArticleDeletionCommand deletion;
    private final EditorCallerFactory callers;
    private final EditorImages images;
    private final EditorViews views;
    private final CenFrames frames;

    private static List<String> selection(final HttpServletRequest request) {
        List<String> values = Arrays.stream(Optional.ofNullable(request.getParameterValues(ARTICLE))
                .orElseGet(() -> new String[0])).distinct().toList();
        if (values.size() > PageSize.MAX_LIMIT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return values;
    }

    /** The parameters of the work list; a faction that the editor does not edit is dropped. */
    private WorkListQuery query(final EditorCaller caller, final HttpServletRequest request) {
        WorkListQuery query = WorkListQuery.of(request);
        return articles.editableFactions(caller).stream().filter(slug -> slug.equals(query.faction())).findFirst()
                .map(query::withFaction).orElseGet(() -> query.withFaction(null));
    }

    private static ModelAndView back(final HttpServletRequest request, final WorkListQuery query, final String code,
                                     final Object... arguments) {
        UserToasts.publish(request, UserToastRequested.of(Severity.WARNING, code, arguments));
        return new ModelAndView("redirect:" + query.url(EditorWorkListController.PATH));
    }

    /**
     * Asks before the deletion. The button of a selection sends a POST request, because the ids of the largest page do not fit
     * into an address; it changes nothing either.
     *
     * @param authentication the authentication of the editor.
     * @param request        the request with the ids of the articles and the parameters of the work list.
     * @param locale         the language of the page.
     * @return the question, or a redirect to the work list if no selected article is left.
     */
    @RequestMapping(path = PATH, method = {RequestMethod.GET, RequestMethod.POST})
    public ModelAndView question(final Authentication authentication, final HttpServletRequest request,
                                 final Locale locale) {
        EditorCaller caller = callers.from(authentication);
        WorkListQuery query = query(caller, request);
        List<UUID> ids = selection(request).stream().map(SelectedArticle::id).flatMap(Optional::stream).toList();
        if (ids.isEmpty()) {
            return back(request, query, ArticleToastListener.NOTHING_SELECTED);
        }
        List<EditorArticleSummary> found = articles.summaries(caller, ids);
        if (found.isEmpty()) {
            return back(request, query, ArticleToastListener.SKIPPED, ids.size());
        }
        // The address of one article opens the question again; a selection has none, so the language bar leads to the list.
        Map<String, String> address = query.all();
        String path = EditorWorkListController.PATH;
        if (found.size() == 1) {
            address.put(ARTICLE, found.getFirst().id().toString());
            path = PATH;
        }
        CenFrame frame = frames.frame(request, locale, null, found.getFirst().faction(), path, address);
        return new ModelAndView(VIEW, "page", views.deletion(EditorFrame.of(
                frame.withTitle(found.size() == 1 ? frame.t().text("editor.delete.title.one")
                        : frame.t().text("editor.delete.title.many", found.size())), request), query, found,
                ids.size() - found.size()));
    }

    /**
     * Deletes the articles of the question.
     *
     * @param authentication the authentication of the editor.
     * @param request        the request with the articles as the page showed them and the parameters of the work list.
     * @return a redirect to the work list.
     */
    @PostMapping(CONFIRM)
    public ModelAndView delete(final Authentication authentication, final HttpServletRequest request) {
        EditorCaller caller = callers.from(authentication);
        WorkListQuery query = query(caller, request);
        Map<UUID, SeenArticle> seen = new LinkedHashMap<>();
        selection(request).stream().map(SelectedArticle::read).flatMap(Optional::stream)
                .forEach(article -> seen.put(article.id(), article.seen()));
        if (seen.isEmpty()) {
            return back(request, query, ArticleToastListener.NOTHING_SELECTED);
        }
        ArticleDeletion done;
        try {
            done = deletion.delete(caller, seen);
        } catch (ConcurrencyFailureException e) {
            // Another transaction won, so this one deleted nothing.
            return back(request, query, ArticleToastListener.SKIPPED, seen.size());
        }
        images.deleteAll(done.images(), Objects.toString(caller.profileId(), null));
        if (!done.skipped().isEmpty()) {
            return back(request, query, ArticleToastListener.SKIPPED, done.skipped().size());
        }
        return new ModelAndView("redirect:" + query.url(EditorWorkListController.PATH));
    }
}
