/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

import java.time.Instant;
import java.util.Collection;

/**
 * The original, non-refreshable access credential is bound to this OIDC login.
 */
final class EditorialBrowserUser extends DefaultOidcUser {
    final String accessToken;
    final Instant deadline;

    // Explicit constructor: it passes the roles and the ID token to super(...), which Lombok cannot express.
    EditorialBrowserUser(Collection<? extends GrantedAuthority> roles, OidcIdToken id, String accessToken, Instant deadline) {
        super(roles, id);
        this.accessToken = accessToken;
        this.deadline = deadline;
    }
}
