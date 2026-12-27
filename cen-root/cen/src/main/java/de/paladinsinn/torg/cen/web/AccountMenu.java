/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import java.util.List;

/**
 * The entries of the banner for a signed-in user (ADR-065): the links to the pages of the own roles, the link to the own
 * profile with its name, and the sign-out, a form with the CSRF token.
 *
 * @param links     the links to the pages of the roles of the user; empty for a user without a role.
 * @param profile   the link to the own profile with the name of the profile; {@code null} without a profile.
 * @param historyOwner the opaque owner of the notification history of the tab (ADR-024); {@code null} without a profile,
 *                  which keeps the history off.
 * @param logoutUrl the target of the sign-out form.
 * @param csrfName  the name of the CSRF parameter.
 * @param csrfToken the CSRF token.
 */
public record AccountMenu(List<Link> links, Link profile, String historyOwner, String logoutUrl, String csrfName,
                          String csrfToken) {
    /**
     * Copies the links.
     */
    public AccountMenu {
        links = List.copyOf(links);
    }

    /**
     * A link of the banner.
     *
     * @param href  the target.
     * @param label the text.
     */
    public record Link(String href, String label) {
    }
}
