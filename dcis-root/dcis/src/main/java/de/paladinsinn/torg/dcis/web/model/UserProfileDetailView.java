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
 * @param issuer          the OpenID Connect issuer; {@code null} if not visible (ADMIN only).
 * @param subject         the OpenID Connect subject; {@code null} if not visible (ADMIN only).
 * @param blacklist       the names of the blocked profiles; {@code null} if not visible.
 * @param canManage       whether the viewer may edit, deactivate, and restore the profile.
 * @param roleChoices     the role check boxes of the admin; empty if the viewer may not change roles.
 * @param canReloadRoles  whether the viewer may reload the roles from the identity provider.
 * @param version         the version of the profile, sent back by the role form.
 * @param roleHistory     the History entry input of the role form; empty for the default text.
 * @param editUrl         the edit page.
 * @param deleteUrl       the target of the deactivation.
 * @param restoreUrl      the target of the restoration.
 * @param rolesUrl        the target of the role form.
 * @param reloadUrl       the target of the role reload.
 * @param historyUrl      the history fragment of the History tab (ADR-053).
 * @param errors          the errors of the role form.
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
        List<String> errors
) {
}
