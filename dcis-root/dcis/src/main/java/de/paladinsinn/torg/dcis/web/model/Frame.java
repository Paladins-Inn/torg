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
 * @param faction     the selected faction (tenant).
 * @param factions    the faction select box.
 * @param languages   the language select box.
 * @param signedIn    whether a user is signed in.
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
        String userName,
        CsrfViewModel csrf,
        String currentUrl,
        List<Option> keptParams
) {
    /**
     * @return the list page of the selected faction.
     */
    public String listUrl() {
        return ctx + "/" + faction + "/";
    }

    /**
     * @return the page to register a new operative in the selected faction.
     */
    public String newUrl() {
        return ctx + "/" + faction + "/new";
    }
}
