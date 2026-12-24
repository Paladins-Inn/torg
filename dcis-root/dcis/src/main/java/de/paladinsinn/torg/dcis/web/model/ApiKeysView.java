/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;

import java.util.List;

/**
 * The API keys tab of a user profile (ADR-061): the keys without secrets with their roles, expiry, and rate limit,
 * and, for the owner, the link to the form of a new key.
 *
 * @param t      the localizer.
 * @param csrf   the CSRF token of the revoke forms; {@code null} without CSRF protection.
 * @param newUrl the form of a new key; {@code null} for a judge or an admin on the profile of another user.
 * @param rows   the keys, the newest first.
 */
public record ApiKeysView(MessageLocalizer t, CsrfViewModel csrf, String newUrl, List<Row> rows) {
    /**
     * Normalizes the rows.
     *
     * @param t      the localizer.
     * @param csrf   the CSRF token.
     * @param newUrl the form of a new key.
     * @param rows   the keys.
     */
    public ApiKeysView {
        rows = rows == null ? List.of() : List.copyOf(rows);
    }

    /**
     * One key in the list.
     *
     * @param id          the id of the key.
     * @param prefix      the non-secret prefix {@code dcis_<id>}.
     * @param description what the owner uses the key for.
     * @param roles       the localized roles of the key.
     * @param created     when the key was created.
     * @param expires     when the key expires: the stored expiry, or for a key of the first version its creation plus
     *                    the maximum lifetime of its roles.
     * @param lastUsed    when the key was last used; empty if never.
     * @param expired     whether the key has expired.
     * @param rateLimit   the localized rate limit.
     * @param editUrl     the form that changes the key; {@code null} for a judge who changes nothing.
     * @param revokeUrl   the target of the revoke form.
     * @param modalId     the id of the confirmation dialog of the revocation.
     */
    public record Row(String id, String prefix, String description, String roles, String created, String expires,
                      String lastUsed, boolean expired, String rateLimit, String editUrl, String revokeUrl,
                      String modalId) {
    }
}
