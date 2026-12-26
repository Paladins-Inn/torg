/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

/**
 * The authorities of the roles of the Torg Codex (ADR-025, ADR-064): the fixed role groups {@code admin} and
 * {@code chief-editor} and the scoped role group {@code editors/<codex-id>} of the role catalogue in
 * {@code application.yaml}. These authorities are no reader ownership: an editorial or administrative role never
 * grants {@code ROLE_<codex-id>} (constitution V).
 */
public final class CodexRoles {
    /** The authority of the role {@code admin}: profiles and system information. */
    public static final String ADMIN = "ROLE_ADMIN";
    /** The authority of the role {@code chief-editor}: every record of the catalog. */
    public static final String CHIEF_EDITOR = "ROLE_CHIEF_EDITOR";
    /** The prefix of the authorities of the scoped role {@code editors/<codex-id>}. */
    public static final String EDITOR_PREFIX = "ROLE_EDITOR_";

    private CodexRoles() {
    }

    /**
     * @param authority an authority; may be {@code null}.
     * @return whether the authority belongs to a role of the role catalogue and therefore is no reader ownership.
     */
    public static boolean isRole(final String authority) {
        return ADMIN.equals(authority) || CHIEF_EDITOR.equals(authority)
                || authority != null && authority.startsWith(EDITOR_PREFIX);
    }
}
