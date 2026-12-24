/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The detail page of a user profile with the role form of the admins (ADR-056). Fields that the viewer may not see are
 * {@code null}.
 *
 * @param frame           the layout data.
 * @param id              the id of the profile.
 * @param name            the name.
 * @param userName        the user name.
 * @param roles           the translated roles.
 * @param publiclyVisible whether the profile is public.
 * @param created         when the profile was created.
 * @param modified        when the profile was last modified.
 * @param deleted         when the profile was deactivated; {@code null} if it is active.
 * @param email           the email address; {@code null} if not visible or not set.
 * @param discordId       the Discord ID; {@code null} if not visible or not set.
 * @param showContact     whether the viewer sees email address and Discord ID (owner, ADMIN).
 * @param timeZone        the time zone of the profile with its offset (ADR-044); {@code null} unless the viewer
 *                        manages the profile.
 * @param issuer          the OpenID Connect issuer; {@code null} if not visible (ADMIN only).
 * @param subject         the OpenID Connect subject; {@code null} if not visible (ADMIN only).
 * @param blacklist       the names of the blocked profiles; {@code null} if not visible.
 * @param canManage       whether the viewer may edit, deactivate, and restore the profile.
 * @param roleChoices     the role check boxes of the roles that the viewer may set on the profile of another user
 *                        (all for an admin, {@code JUDGE} for an orga); empty if the viewer sets none.
 * @param canReloadRoles  whether the viewer may reload the roles from the identity provider.
 * @param version         the version of the profile, sent back by the role form.
 * @param roleHistory     the History entry input of the role form; empty for the default text.
 * @param editUrl         the edit page.
 * @param deleteUrl       the target of the deactivation.
 * @param restoreUrl      the target of the restoration.
 * @param rolesUrl        the target of the role form.
 * @param reloadUrl       the target of the role reload.
 * @param historyUrl      the history fragment of the History tab (ADR-053).
 * @param briefingsUrl    the fragment with the briefings of the Missions tab; {@code null} if the tab is hidden.
 * @param reportsUrl      the fragment with the reports of the Reports tab; {@code null} if the tab is hidden.
 * @param operativesUrl   the fragment with the operatives of the Operatives tab; {@code null} if the tab is hidden.
 * @param activeTab       the tab shown first: {@code details}, {@code briefings}, {@code reports}, or
 *                        {@code handler}.
 * @param commanderFactions the commander factions above the list of the Missions tab; {@code null} if the tab is
 *                        hidden.
 * @param errors          the errors of the role form.
 * @param ownRoles        the self-service of the roles and the resignations of the own profile; {@code null} on the
 *                        profile of another user and for an admin, who uses the role form.
 */
public record UserProfileDetailView(
        Frame frame,
        String id,
        String name,
        String userName,
        List<String> roles,
        boolean publiclyVisible,
        String created,
        String modified,
        String deleted,
        String email,
        String discordId,
        boolean showContact,
        String timeZone,
        String issuer,
        String subject,
        List<String> blacklist,
        boolean canManage,
        List<Option> roleChoices,
        boolean canReloadRoles,
        Integer version,
        String roleHistory,
        String editUrl,
        String deleteUrl,
        String restoreUrl,
        String rolesUrl,
        String reloadUrl,
        String historyUrl,
        String briefingsUrl,
        String reportsUrl,
        String operativesUrl,
        String activeTab,
        CommanderFactionsView commanderFactions,
        List<String> errors,
        OwnRolesView ownRoles
) {
    /** The tab with the facts of the profile. */
    public static final String TAB_DETAILS = "details";
    /** The Missions tab with the briefings of a commander. */
    public static final String TAB_BRIEFINGS = "briefings";
    /** The Reports tab with the reports of a commander. */
    public static final String TAB_REPORTS = "reports";
    /** The former name of the commander tab; it opens the Missions tab, so old links keep working. */
    public static final String TAB_COMMANDER = "commander";
    /** The Operatives tab with the operatives of a handler (formerly the Handler tab; the role HANDLER stays). */
    public static final String TAB_OPERATIVES = "operatives";
    /** The former name of the Operatives tab; it opens the Operatives tab, so old links keep working. */
    public static final String TAB_HANDLER = "handler";

    /**
     * @return {@code true} if the Missions and the Reports tab of a commander are shown.
     */
    public boolean hasCommanderTabs() {
        return briefingsUrl != null;
    }

    /**
     * @return {@code true} if the Operatives tab with the operatives of a handler is shown.
     */
    public boolean hasOperativesTab() {
        return operativesUrl != null;
    }

    /**
     * @return {@code true} if the Operatives tab is shown; the former name of {@link #hasOperativesTab()}.
     */
    public boolean hasHandlerTab() {
        return hasOperativesTab();
    }

    /**
     * @param tab a tab name.
     * @return {@code true} if the tab is the one shown first.
     */
    public boolean active(final String tab) {
        return tab.equals(activeTab);
    }
}
