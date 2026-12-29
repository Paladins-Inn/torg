/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.application.paging.PageSizeSelector;
import de.paladinsinn.torg.core.persistence.history.ChangeKind;
import de.paladinsinn.torg.core.persistence.history.RevisionPage;
import lombok.Builder;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongPredicate;

/**
 * The history of an object for the fragment {@code torg/history/history.jte} (ADR-053, ADR-066).
 *
 * @param id     the id of the fragment and the start of the ids of its controls, unique on the page.
 * @param t      the texts.
 * @param url    the URL of the fragment: the target of the filter and of the form.
 * @param filter the filter; {@code null} for none.
 * @param form   the form of a manual entry; {@code null} if the reader adds none.
 * @param rows   the entries of the page, the newest first.
 * @param paging the paging.
 */
@Builder
public record HistoryView(String id, HistoryTexts t, String url, HistoryFilter filter, HistoryForm form,
                          List<HistoryRow> rows, HistoryPaging paging) {
    /** The name of the view. */
    public static final String VIEW = "torg/history/history";

    /**
     * The history of an object that has no history entries of its own, from the revisions of the change log: without a
     * filter and without manual entries.
     *
     * @param id        the id of the fragment.
     * @param t         the texts.
     * @param url       the URL of the fragment; {@code <url>/<revision>/changes} shows the changed values.
     * @param revisions the page of the revisions, {@code ChangeLog.findRevisions}.
     * @param page      the page, starting at 1.
     * @param size      the size of a page.
     * @param times     formats a time in the zone of the reader.
     * @param authors   the name of a user profile; {@code null} if the reader may not see it. It gets {@code null} for a
     *                  revision without an actor.
     * @return the history.
     */
    @SuppressWarnings("java:S107") // the page and the two lookups of the application
    public static HistoryView ofRevisions(final String id, final HistoryTexts t, final String url,
                                          final RevisionPage revisions, final int page, final int size,
                                          final Function<Instant, String> times, final Function<UUID, String> authors) {
        return ofRevisions(id, t, url, revisions, page, size, times, authors, revision -> true);
    }

    /**
     * The history of an object whose former states the reader may not all read.
     *
     * @param id        the id of the fragment.
     * @param t         the texts.
     * @param url       the URL of the fragment.
     * @param revisions the page of the revisions.
     * @param page      the page, starting at 1.
     * @param size      the size of a page.
     * @param times     formats a time in the zone of the reader.
     * @param authors   the name of a user profile; {@code null} if the reader may not see it.
     * @param readable  whether the reader may read the values of a revision; the others offer no changes.
     * @return the history.
     */
    @SuppressWarnings("java:S107") // the page and the lookups of the application
    public static HistoryView ofRevisions(final String id, final HistoryTexts t, final String url,
                                          final RevisionPage revisions, final int page, final int size,
                                          final Function<Instant, String> times, final Function<UUID, String> authors,
                                          final LongPredicate readable) {
        return ofRevisions(id, t, url, revisions, page, size, null, times, authors, readable);
    }

    /**
     * The history of an object whose former states the reader may not all read, with a selectable page size (ADR-054).
     *
     * @param id        the id of the fragment.
     * @param t         the texts.
     * @param url       the URL of the fragment.
     * @param revisions the page of the revisions.
     * @param page      the page, starting at 1.
     * @param size      the page size.
     * @param requested whether the request carried the page size; only then the links of the pages carry it too.
     * @param times     formats a time in the zone of the reader.
     * @param authors   the name of a user profile; {@code null} if the reader may not see it.
     * @param readable  whether the reader may read the values of a revision; the others offer no changes.
     * @return the history.
     */
    @SuppressWarnings("java:S107") // the page and the lookups of the application
    public static HistoryView ofRevisions(final String id, final HistoryTexts t, final String url,
                                          final RevisionPage revisions, final int page, final PageSize size,
                                          final boolean requested, final Function<Instant, String> times,
                                          final Function<UUID, String> authors, final LongPredicate readable) {
        return ofRevisions(id, t, url, revisions, page, size.limit(),
                new PageSizeSelector(size, requested, revisions.total(), Map.of()), times, authors, readable);
    }

    @SuppressWarnings("java:S107") // the page and the lookups of the application
    private static HistoryView ofRevisions(final String id, final HistoryTexts t, final String url,
                                           final RevisionPage revisions, final int page, final int size,
                                           final PageSizeSelector sizes, final Function<Instant, String> times,
                                           final Function<UUID, String> authors, final LongPredicate readable) {
        String chosen = sizes != null && sizes.requested()
                ? "&" + PageSize.PARAMETER + "=" + sizes.size().value() : "";
        List<HistoryRow> rows = revisions.content().stream().map(revision -> HistoryRow.builder()
                .date(times.apply(revision.created())).type(t.text(key(revision.kind())))
                .author(authors.apply(revision.actor())).changesUrl(readable.test(revision.revision())
                        ? url + "/" + revision.revision() + "/changes" : null).build()).toList();
        int pages = (int) Math.ceilDiv(revisions.total(), size);
        return HistoryView.builder().id(id).t(t).url(url).rows(rows)
                .paging(HistoryPaging.of(page, pages, number -> url + "?page=" + number + chosen).withSizes(sizes)).build();
    }

    private static String key(final ChangeKind kind) {
        return switch (kind) {
            case CREATED -> "history.kind.created";
            case CHANGED -> "history.kind.changed";
            case REMOVED -> "history.kind.removed";
        };
    }
}
