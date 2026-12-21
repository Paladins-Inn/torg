/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;

import java.util.List;

/**
 * Everything the layout (page frame and sidebar) of every page needs.
 *
 * @param t           the localizer for every visible text.
 * @param ctx         the context path, prefixed to every absolute URL.
 * @param faction     the faction (tenant) of the page: the one selected in the session, or the faction of the shown
 *                    operative.
 * @param factions    the faction select box.
 * @param languages   the language select box.
 * @param signedIn    whether a user is signed in.
 * @param privileged  whether the user may change every data object, factions included (ORGA, ADMIN).
 * @param userName    the name of the signed in user.
 * @param csrf        the CSRF token; only for signed in users, so anonymous browsing creates no session.
 * @param currentUrl  the URL of the current page, target of the language switch.
 * @param keptParams  the query parameters preserved by the language switch.
 */
public record Frame(
        MessageLocalizer t,
        String ctx,
        String faction,
        List<Option> factions,
        List<Option> languages,
        boolean signedIn,
        boolean privileged,
        String userName,
        CsrfViewModel csrf,
        String currentUrl,
        List<Option> keptParams
) {
    /** The path of the operative pages; the tenant is never part of a URL (ADR-043). */
    public static final String OPERATIVES = "/operative";
    /** The path of the faction pages (ADR-043). */
    public static final String FACTIONS = "/factions";

    /**
     * @return the list page; it shows the faction selected in the session.
     */
    public String listUrl() {
        return ctx + OPERATIVES;
    }

    /**
     * @return the page to register a new operative in the faction selected in the session.
     */
    public String newUrl() {
        return ctx + OPERATIVES + "/new";
    }

    /**
     * @param id the id of the operative.
     * @return the detail page of the operative.
     */
    public String operativeUrl(final Object id) {
        return ctx + OPERATIVES + "/" + id;
    }

    /**
     * @return the target of the faction select box, which stores the selection in the session.
     */
    public String factionUrl() {
        return ctx + "/faction";
    }

    /**
     * @return the list of the factions.
     */
    public String factionListUrl() {
        return ctx + FACTIONS;
    }

    /**
     * @return the page to create a faction (ORGA, ADMIN).
     */
    public String newFactionUrl() {
        return ctx + FACTIONS + "/new";
    }

    /**
     * @param slug the slug of the faction.
     * @return the detail page of the faction.
     */
    public String factionPageUrl(final String slug) {
        return ctx + FACTIONS + "/" + slug;
    }
}
