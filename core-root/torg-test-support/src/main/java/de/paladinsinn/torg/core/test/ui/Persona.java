/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import java.util.List;

/**
 * A synthetic user of the UI tests (ADR-058).
 *
 * <p>The {@link OidcStandIn} signs a persona in with its values in the claims {@code sub}, {@code preferred_username},
 * {@code name}, and {@code groups} of the tokens. The anonymous persona has no subject and never signs in.</p>
 *
 * @param subject     the claim {@code sub}; {@code null} for the anonymous persona
 * @param userName    the claim {@code preferred_username}; {@code null} for the anonymous persona
 * @param displayName the claim {@code name}; {@code null} for the anonymous persona
 * @param groups      the claim {@code groups}, from which the applications read the roles; copied, so it cannot change
 */
public record Persona(String subject, String userName, String displayName, List<String> groups) {
    private static final Persona ANONYMOUS = new Persona(null, null, null, List.of());

    /**
     * Copies the groups.
     */
    public Persona {
        groups = List.copyOf(groups);
    }

    /**
     * @return the visitor who does not sign in: no subject, no user name, no display name, and no groups
     */
    public static Persona anonymous() {
        return ANONYMOUS;
    }

    /**
     * @return {@code true} if the persona has no subject and so does not sign in
     */
    public boolean isAnonymous() {
        return subject == null;
    }
}
