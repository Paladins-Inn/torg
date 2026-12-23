/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Driving port: the public bulletin board of a faction (tenant, ADR-043), for the home page of the web UI. Anybody may
 * read it, also anonymous visitors: it shows only teasers without internal or personal data ({@link NoteTeaser},
 * {@link BriefingTeaser}). The details of an entry stay behind the rules of its own queries. The location of a briefing
 * is shown to signed in callers only.
 *
 * <p>The bulletin board serves the web UI only and has no REST adapter (decision of the user, 2026-12-23).</p>
 *
 * @author klenkes74
 * @since 2.1.1
 */
public interface BulletinBoardQuery {
    /**
     * Lists the notes to operatives of the faction that are published, not deleted, and active on the day of the time
     * ({@code NoteToOperatives#isActiveOn}), the latest publish date first.
     *
     * @param faction the faction (tenant) slug.
     * @param at      a time of the day to show; {@code null} for now.
     * @return the teasers of the active notes.
     * @throws UnknownFactionException if the faction is not known.
     */
    List<NoteTeaser> activeNotes(String faction, OffsetDateTime at);

    /**
     * Pages the briefings of the faction with open places at or after a time, the earliest date first: briefings
     * that are not deleted, of published missions that are not deleted. The board never shows briefings of the past:
     * a time before now counts as now. The teasers carry the location only for a signed in caller; an anonymous caller
     * gets {@code null}.
     *
     * @param faction the faction (tenant) slug.
     * @param from    the earliest date of a briefing (inclusive); {@code null} or a time before now for now.
     * @param request the requested page.
     * @param caller  the reader; anonymous visitors included.
     * @return a page of the teasers of the briefings.
     * @throws UnknownFactionException if the faction is not known.
     */
    Page<BriefingTeaser> openBriefings(String faction, OffsetDateTime from, PageRequest request,
                                       OperativeCaller caller);
}
