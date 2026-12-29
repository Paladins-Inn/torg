/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.api.admin.EditorialAuthors;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.persistence.history.ChangeKind;
import de.paladinsinn.torg.core.persistence.history.FieldChange;
import de.paladinsinn.torg.core.persistence.history.ObjectRevision;
import de.paladinsinn.torg.core.persistence.history.RevisionPage;
import de.paladinsinn.torg.core.persistence.history.web.ChangesView;
import de.paladinsinn.torg.core.persistence.history.web.HistoryTexts;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The history of a catalog entry in the editor (ADR-025, ADR-066), with the shared fragments of torg-persistence: the
 * revisions of the entry and their changed values. The use case checks the editorial scope for the entry and for each state
 * that it shows. The answers hold source text of the publications, so no cache keeps them. The texts are English like the
 * rest of the editor (ADR-044).
 */
@Controller
@RequestMapping(EditorialActionPages.BASE + "{area}/{id}/history")
@RequiredArgsConstructor
class EditorialHistoryController {
    /** The entries of a page. */
    static final int PAGE_SIZE = 10;
    private static final String ID = "editorial-history";
    private static final String VIEW = "view";
    private static final String NAME = "name";
    private final EditorialHistoryQuery history;
    private final EditorialAuthors authors;
    private final EditorialActionPages pages;
    private final UserTime time;

    /** The revisions of the entry. */
    @GetMapping
    String revisions(@PathVariable final String area, @PathVariable final UUID id,
                     @RequestParam(defaultValue = "1") final int page, final Authentication authentication,
                     final Model model, final HttpServletRequest request, final HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        try {
            int shown = Math.max(page, 1);
            var found = history.revisions(area, id, shown - 1, PAGE_SIZE);
            Set<Long> readable = found.content().stream().filter(EditorialHistoryQuery.Revision::readable)
                    .map(EditorialHistoryQuery.Revision::revision).collect(Collectors.toSet());
            var revisions = new RevisionPage(found.content().stream().map(revision -> new ObjectRevision(
                    revision.revision(), revision.created(), revision.actor(),
                    ChangeKind.valueOf(revision.kind().name()))).toList(), found.total());
            model.addAttribute(VIEW, HistoryView.ofRevisions(ID, HistoryTexts.forLocale(Locale.ENGLISH),
                    EditorialActionPages.BASE + area + "/" + id + "/history", revisions, shown, PAGE_SIZE, time::dateTime,
                    actor -> authors.find(actor, authentication).map(UserProfile::getName).orElse(null),
                    readable::contains));
            return HistoryView.VIEW;
        } catch (EditorialCatalogException failure) {
            return pages.failed(failure, model, request, response);
        }
    }

    /** The changed values of a revision. */
    @GetMapping("/{revision}/changes")
    String changes(@PathVariable final String area, @PathVariable final UUID id, @PathVariable final long revision,
                   final Model model, final HttpServletRequest request, final HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        try {
            var found = history.changes(area, id, revision);
            model.addAttribute(VIEW, ChangesView.of(HistoryTexts.forLocale(Locale.ENGLISH), found.previousKnown(),
                    found.changes().stream().map(change -> new FieldChange(change.field().key(),
                            shown(change, change.before()), shown(change, change.after()))).toList(),
                    new EditorialChangeLabels(found.changes().stream().map(EditorialHistoryQuery.Change::field).toList()),
                    time::dateTime));
            return ChangesView.VIEW;
        } catch (EditorialCatalogException failure) {
            return pages.failed(failure, model, request, response);
        }
    }

    /** The members of a relationship show their names. */
    private static Object shown(final EditorialHistoryQuery.Change change, final Object value) {
        return change.field().relationship() && value instanceof Collection<?> members
                ? members.stream().map(member -> ((Map<?, ?>) member).get(NAME)).toList() : value;
    }
}
