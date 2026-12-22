/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;


import java.util.List;
import java.util.UUID;

/**
 * Everything the layout (page frame and sidebar) of every page needs.
 *
 * @param t           the localizer for every visible text.
 * @param ctx         the context path, prefixed to every absolute URL.
 * @param faction     the faction (tenant) of the page: the one selected in the session, or the faction of the shown
 *                    operative.
 * @param brand       the system name and the cosm logo of the faction.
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
        Brand brand,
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
    /** The path of the mission pages. */
    public static final String MISSIONS = "/missions";
    /** The path of the briefing pages. */
    public static final String BRIEFINGS = "/briefings";
    /** The path of the debrief pages. */
    public static final String DEBRIEFS = "/debriefs";
    /** The path of the report pages. */
    public static final String REPORTS = "/reports";
    /** The path of the pages of the notes to operatives. */
    public static final String NOTES_TO_OPERATIVES = "/notes-to-operatives";
    /** The path of the user profile pages; a commander and a handler are user profiles, named by id (ADR-056). */
    public static final String USER_PROFILES = "/user-profile";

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

    /**
     * @param path one of the path constants of this record.
     * @return the absolute URL of the path below the context path.
     */
    public String url(final String path) {
        return ctx + path;
    }

    /**
     * @param id the id of the mission.
     * @return the detail page of the mission.
     */
    public String missionUrl(final Object id) {
        return ctx + MISSIONS + "/" + id;
    }

    /**
     * @param id the id of the briefing.
     * @return the detail page of the briefing.
     */
    public String briefingUrl(final Object id) {
        return ctx + BRIEFINGS + "/" + id;
    }

    /**
     * @param id the id of the debrief.
     * @return the detail page of the debrief.
     */
    public String debriefUrl(final Object id) {
        return ctx + DEBRIEFS + "/" + id;
    }

    /**
     * @param commander the id of the user profile of the commander.
     * @return the page of the commander: the Commander tab of the user profile.
     */
    public String commanderUrl(final UUID commander) {
        return ctx + USER_PROFILES + "/" + commander + "?tab=commander";
    }

    /**
     * @param profile the id of the user profile.
     * @return the fragment with the operatives of the profile, loaded into the Handler tab.
     */
    public String profileOperativesUrl(final UUID profile) {
        return ctx + USER_PROFILES + "/" + profile + "/operatives";
    }

    /**
     * @param profile the id of the user profile of the commander.
     * @return the fragment with the briefings of the commander, loaded into the Commander tab.
     */
    public String profileBriefingsUrl(final UUID profile) {
        return ctx + USER_PROFILES + "/" + profile + "/briefings";
    }

    /**
     * @param profile the id of the user profile of the commander.
     * @return the fragment with the reports of the commander, loaded into the Commander tab.
     */
    public String profileReportsUrl(final UUID profile) {
        return ctx + USER_PROFILES + "/" + profile + "/reports";
    }
}
