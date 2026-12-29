/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.support.Factions;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * The faction (tenant) of the UI (ADR-043): the faction selected in the sidebar, kept in the HTTP session. Reading
 * never creates a session, and the stored value is checked against the known factions on every use; a value
 * that is missing or no longer known (for example a deleted faction) falls back to the default faction.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FactionSelection {
    /** The session attribute holding the selected faction slug. */
    static final String ATTRIBUTE = FactionSelection.class.getName() + ".faction";

    private final Factions factions;

    /**
     * @param request the current request.
     * @return the faction selected in the session, or the default faction.
     */
    public String current(final HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object stored = session == null ? null : session.getAttribute(ATTRIBUTE);
        if (stored instanceof String slug && factions.isKnown(slug)) {
            return slug;
        }
        if (stored != null) {
            log.debug("Ignoring a faction of the session that is not configured. faction={}", stored);
        }
        return factions.defaultFaction();
    }

    /**
     * Stores the faction in the session.
     *
     * @param request the current request.
     * @param slug    the selected faction slug.
     * @return the selected faction.
     * @throws de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException if the faction is not configured;
     *         the session is not changed.
     */
    public String select(final HttpServletRequest request, final String slug) {
        String faction = factions.require(slug);
        request.getSession().setAttribute(ATTRIBUTE, faction);
        return faction;
    }

    /**
     * @param slug the faction that a form names; {@code null} for none.
     * @return the named faction, otherwise the default faction, whatever faction the session shows.
     * @throws de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException if nobody knows the faction.
     */
    public String chosen(final String slug) {
        return factions.resolve(slug);
    }
}
