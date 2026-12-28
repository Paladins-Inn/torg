/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.core.content.article.ArticleLanguage;
import de.paladinsinn.torg.core.content.image.web.FramedImage;
import de.paladinsinn.torg.core.content.image.web.FramedImages;
import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBarView;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.security.security.LoginReturnTo;
import de.paladinsinn.torg.dcis.support.PortraitUrls;
import de.paladinsinn.torg.dcis.web.PageRequests;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Everything the layout (page frame and sidebar) of every page needs.
 *
 * @param t           the localizer for every visible text.
 * @param ctx         the context path, prefixed to every absolute URL.
 * @param faction     the faction (tenant) of the page: the one selected in the session, or the faction of the shown
 *                    operative.
 * @param brand       the system name and the cosm logo of the faction.
 * @param factions    the faction select box.
 * @param languages   the supported languages: the tag, the name in the language itself, and whether it is the
 *                    current one; the source of {@link #languageLinks()}.
 * @param signedIn    whether a user is signed in.
 * @param privileged  whether the user may change every data object, factions included (ORGA, ADMIN).
 * @param userName    the name of the user profile of the signed in user, for the button of the own profile; the user name
 *                    without a profile.
 * @param csrf        the CSRF token; only for signed in users, so anonymous browsing creates no session.
 * @param currentUrl  the URL of the current page, target of the language switch.
 * @param keptParams  the query parameters preserved by the language links.
 * @param notice      the notification that the page shows, for example after a redirect to the home page;
 *                    {@code null} for none.
 * @param manager     whether the user reads deleted entries (ORGA, JUDGE, ADMIN; ADR-007). For another user, the tile
 *                    of a deleted entry loads no detail page but shows the notification {@link Notice#NOT_FOUND}.
 * @param systemInformation the bar of the system information above the content (ADR-059), for every visitor;
 *                    {@code null} without a message in its time window.
 * @param admin       whether the user is an administrator and sees the admin menu (the role {@code ADMIN} only).
 * @param images      the images of the page, which read their framings together (ADR-042).
 * @param statusUrl   the address of the status page that the footer links ({@code dcis.status-url}); {@code null} or
 *                    blank for no link. Read it through {@link #statusLink()}.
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
        List<Option> keptParams,
        Notice notice,
        boolean manager,
        SystemInformationBarView systemInformation,
        boolean admin,
        FramedImages images,
        String statusUrl
) {
    /** The images of a page without the image function: none has a framing (ADR-042). */
    public static final ImageQuery NO_FRAMINGS = id -> Optional.empty();
    /** The path of the home page. */
    public static final String HOME = "/";
    /** The path of the admin pages of the system information (ADR-059); they are for the role ADMIN only. */
    public static final String SYSTEM_INFORMATION = "/admin/system-information";
    /** The path of the admin page of the evidences of the consents (ADR-041); it is for the role ADMIN only. */
    public static final String NEWS_CONSENT_EVIDENCE = "/admin/news-consent-evidence";
    /** The path of the operative pages; the tenant is never part of a URL (ADR-043). */
    public static final String OPERATIVES = "/operative";
    /** The path of the faction pages (ADR-043). */
    public static final String FACTIONS_PATH = "/factions";
    /** The path of the mission pages. */
    public static final String MISSIONS = "/missions";
    /** The decision points of the campaign (ADR-062). */
    public static final String DECISION_POINTS = "/history";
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
    /** The path of the arbitration pages; arbitrations are global and need a login (ADR-060). */
    public static final String ARBITRATIONS = "/arbitrations";
    /**
     * The list of the user profiles in the admin menu: the shared list of torg-security with the locked and the closed
     * profiles (ADR-064); only the role {@code ADMIN} lists them.
     */
    public static final String ADMIN_USER_PROFILES = USER_PROFILES + "?includeLocked=true&includeClosed=true";
    /** The path of the own user profile; it needs a login (ADR-056). */
    public static final String OWN_USER_PROFILE = USER_PROFILES + "/me";
    /** The request parameter that switches the language (ADR-044). */
    public static final String LANGUAGE = "lang";
    /** The path of the flags of the languages, served by {@code torg-content} (ADR-054). */
    public static final String FLAGS = "/torg/flags";

    /**
     * The layout data of a page without a bar of the system information, for a user who is no administrator, and
     * without framings: every image shows as it is.
     *
     * @param t          the localizer for every visible text.
     * @param ctx        the context path, prefixed to every absolute URL.
     * @param faction    the faction (tenant) of the page.
     * @param brand      the system name and the cosm logo of the faction.
     * @param factions   the faction select box.
     * @param languages  the supported languages, the source of {@link #languageLinks()}.
     * @param signedIn   whether a user is signed in.
     * @param privileged whether the user may change every data object, factions included (ORGA, ADMIN).
     * @param userName   the name of the signed in user.
     * @param csrf       the CSRF token; only for signed in users.
     * @param currentUrl the URL of the current page, target of the language switch.
     * @param keptParams the query parameters preserved by the language links.
     * @param notice     the notification that the page shows; {@code null} for none.
     * @param manager    whether the user reads deleted entries.
     */
    // Explicit constructor: it is a record overload that fills the system information, the admin flag, the images, and
    // the status address.
    public Frame(final MessageLocalizer t, final String ctx, final String faction, final Brand brand,
                 final List<Option> factions, final List<Option> languages, final boolean signedIn,
                 final boolean privileged, final String userName, final CsrfViewModel csrf, final String currentUrl,
                 final List<Option> keptParams, final Notice notice, final boolean manager) {
        this(t, ctx, faction, brand, factions, languages, signedIn, privileged, userName, csrf, currentUrl, keptParams,
                notice, manager, null, false, new FramedImages(NO_FRAMINGS), null);
    }

    /**
     * The layout data of a page without a notification.
     *
     * @param t          the localizer for every visible text.
     * @param ctx        the context path, prefixed to every absolute URL.
     * @param faction    the faction (tenant) of the page.
     * @param brand      the system name and the cosm logo of the faction.
     * @param factions   the faction select box.
     * @param languages  the supported languages, the source of {@link #languageLinks()}.
     * @param signedIn   whether a user is signed in.
     * @param privileged whether the user may change every data object, factions included (ORGA, ADMIN).
     * @param userName   the name of the signed in user.
     * @param csrf       the CSRF token; only for signed in users.
     * @param currentUrl the URL of the current page, target of the language switch.
     * @param keptParams the query parameters preserved by the language switch.
     */
    // Explicit constructor: it is a record overload that fills the omitted notification with null and the manager
    // flag with the privilege.
    public Frame(final MessageLocalizer t, final String ctx, final String faction, final Brand brand,
                 final List<Option> factions, final List<Option> languages, final boolean signedIn,
                 final boolean privileged, final String userName, final CsrfViewModel csrf, final String currentUrl,
                 final List<Option> keptParams) {
        this(t, ctx, faction, brand, factions, languages, signedIn, privileged, userName, csrf, currentUrl, keptParams,
                null, privileged);
    }

    /**
     * The layout data of a page whose user reads deleted entries exactly when privileged.
     *
     * @param t          the localizer for every visible text.
     * @param ctx        the context path, prefixed to every absolute URL.
     * @param faction    the faction (tenant) of the page.
     * @param brand      the system name and the cosm logo of the faction.
     * @param factions   the faction select box.
     * @param languages  the supported languages, the source of {@link #languageLinks()}.
     * @param signedIn   whether a user is signed in.
     * @param privileged whether the user may change every data object, factions included (ORGA, ADMIN); also the
     *                   manager flag.
     * @param userName   the name of the signed in user.
     * @param csrf       the CSRF token; only for signed in users.
     * @param currentUrl the URL of the current page, target of the language switch.
     * @param keptParams the query parameters preserved by the language links.
     * @param notice     the notification that the page shows; {@code null} for none.
     */
    // Explicit constructor: it is a record overload that fills the omitted manager flag with the privilege.
    public Frame(final MessageLocalizer t, final String ctx, final String faction, final Brand brand,
                 final List<Option> factions, final List<Option> languages, final boolean signedIn,
                 final boolean privileged, final String userName, final CsrfViewModel csrf, final String currentUrl,
                 final List<Option> keptParams, final Notice notice) {
        this(t, ctx, faction, brand, factions, languages, signedIn, privileged, userName, csrf, currentUrl, keptParams,
                notice, privileged);
    }

    /**
     * @return the address of the status page without surrounding blanks, for the link in the footer; {@code null} if
     *         none is configured, so the footer shows no link.
     */
    public String statusLink() {
        return statusUrl == null || statusUrl.isBlank() ? null : statusUrl.strip();
    }

    /**
     * The language bar of the sidebar: one link for each supported language to the current page in that language. The
     * links keep the query parameters of a GET page ({@link #keptParams}) and add the parameter {@value #LANGUAGE};
     * they need no JavaScript. The flags come from {@code torg-content} below {@code /torg/flags} (ADR-054).
     *
     * @return the entries in the order of the supported languages.
     */
    public List<LanguageLink> languageLinks() {
        StringBuilder query = new StringBuilder();
        for (Option kept : keptParams) {
            query.append(encode(kept.value())).append('=').append(encode(kept.label())).append('&');
        }
        String base = (currentUrl == null ? "" : currentUrl) + "?" + query + LANGUAGE + "=";
        return languages.stream()
                .map(language -> new LanguageLink(language.value(), language.label(),
                        base + encode(language.value()), flagUrl(language), language.selected()))
                .toList();
    }

    private String flagUrl(final Option language) {
        String flag = new ArticleLanguage(Locale.forLanguageTag(language.value()).getLanguage(), language.label(),
                language.selected()).flag();
        return flag == null ? null : ctx + FLAGS + "/" + flag;
    }

    private static String encode(final String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    /**
     * An image of the page, for a use with its framing ({@link ImageUse}, ADR-042).
     *
     * @param url the stored address: {@code /images/<id>} of an uploaded image, or an external {@code https} address;
     *            {@code null} for no image.
     * @return the image with its address below the context path; {@code null} without an image.
     */
    public FramedImage image(final String url) {
        return images.of(PortraitUrls.resolve(url, ctx), ImageUrls.idOf(url).orElse(null));
    }

    /**
     * @return the home page, the target of the logo.
     */
    public String homeUrl() {
        return url(HOME);
    }

    /**
     * @return the start of the login with the identity provider, offered by the sidebar and by the notification
     *         {@link Notice#LOGIN_REQUIRED}.
     */
    public String loginUrl() {
        return ctx + "/oauth2/authorization/sso";
    }

    /**
     * The login link of the sidebar: the start of the login with the current page as the page to return to after the
     * login (parameter {@code returnTo}, ADR-064). The page keeps the query of a GET page ({@link #keptParams}) without
     * the notification and the language. A page that shows the notification {@link Notice#LOGIN_REQUIRED} or
     * {@link Notice#LOGIN_FAILED} names no page: the request that needed the login is saved in the session, and the
     * login returns to it. A current page that is no page of the UI ({@link PageRequests#LOGIN_RETURN_TO}) is left out
     * as well.
     *
     * @return the start of the login, with the page to return to if there is one.
     */
    public String loginReturnUrl() {
        if (notice == Notice.LOGIN_REQUIRED || notice == Notice.LOGIN_FAILED || currentUrl == null
                || !currentUrl.startsWith(ctx)) {
            return loginUrl();
        }
        String query = keptParams.stream()
                .map(kept -> encode(kept.value()) + "=" + encode(kept.label()))
                .collect(Collectors.joining("&"));
        String page = currentUrl.substring(ctx.length()) + (query.isEmpty() ? "" : "?" + query);
        return LoginReturnTo.link(loginUrl(), PageRequests.LOGIN_RETURN_TO.validate(page).orElse(null));
    }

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
        return ctx + FACTIONS_PATH;
    }

    /**
     * @return the page to create a faction (ORGA, ADMIN).
     */
    public String newFactionUrl() {
        return ctx + FACTIONS_PATH + "/new";
    }

    /**
     * @param slug the slug of the faction.
     * @return the detail page of the faction.
     */
    public String factionPageUrl(final String slug) {
        return ctx + FACTIONS_PATH + "/" + slug;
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
     * @param id the id of the decision point.
     * @return the detail page of the decision point (ADR-062).
     */
    public String decisionPointUrl(final Object id) {
        return ctx + DECISION_POINTS + "/" + id;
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
     * @return the page of the commander: the Missions tab of the user profile.
     */
    public String commanderUrl(final UUID commander) {
        return ctx + USER_PROFILES + "/" + commander + "?tab=briefings";
    }

    /**
     * @param profile the id of the user profile.
     * @return the fragment with the operatives of the profile, loaded into the Operatives tab.
     */
    public String profileOperativesUrl(final UUID profile) {
        return ctx + USER_PROFILES + "/" + profile + "/operatives";
    }

    /**
     * @param profile the id of the user profile of the commander.
     * @return the fragment with the briefings of the commander, loaded into the Missions tab.
     */
    public String profileBriefingsUrl(final UUID profile) {
        return ctx + USER_PROFILES + "/" + profile + "/briefings";
    }

    /**
     * @param profile the id of the user profile of the commander.
     * @return the fragment with the reports of the commander, loaded into the Reports tab.
     */
    public String profileReportsUrl(final UUID profile) {
        return ctx + USER_PROFILES + "/" + profile + "/reports";
    }
}
