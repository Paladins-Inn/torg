/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The caller of a use case of the shared security function (ADR-064), built by the security adapter from the active
 * security context. The roles are role names of the role catalogue, for example {@code admin} or {@code editors/CORE},
 * not authorities.
 *
 * @param profileId the id of the own profile; {@code null} without profile.
 * @param issuer    the OpenID Connect issuer; {@code null} for anonymous callers.
 * @param subject   the OpenID Connect subject; {@code null} for anonymous callers.
 * @param roles     the roles of the caller.
 */
public record SecurityCaller(UUID profileId, String issuer, String subject, Set<String> roles) {
    /**
     * Copies the roles.
     */
    public SecurityCaller {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    /**
     * @return a caller without identity and roles.
     */
    public static SecurityCaller anonymous() {
        return new SecurityCaller(null, null, null, Set.of());
    }

    /**
     * @return {@code true} if the caller has no OpenID Connect identity.
     */
    public boolean isAnonymous() {
        return issuer == null || subject == null;
    }

    /**
     * @param issuer  an issuer.
     * @param subject a subject.
     * @return {@code true} if the caller has exactly this immutable identity.
     */
    public boolean hasIdentity(final String issuer, final String subject) {
        return !isAnonymous() && this.issuer.equals(issuer) && this.subject.equals(subject);
    }

    /**
     * @param id the id of a profile.
     * @return {@code true} if the caller signed in with the profile.
     */
    public boolean owns(final UUID id) {
        return !isAnonymous() && profileId != null && profileId.equals(id);
    }

    /**
     * @return the id for logs: the profile id, or {@code anonymous}; never a name.
     */
    public String logId() {
        return profileId == null ? "anonymous" : Objects.toString(profileId);
    }
}
