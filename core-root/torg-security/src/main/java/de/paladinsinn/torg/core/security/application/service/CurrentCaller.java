/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import lombok.extern.slf4j.Slf4j;

import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * The caller of a privileged change of a user profile with the roles that count now (ADR-064). The roles of a web
 * session, a bearer token, or an API key are older than the change, so a role that the caller lost meanwhile would
 * still authorize it. The caller of a change therefore has only the roles that both the request and the stored profile
 * of the caller hold; the stored profile never adds a role.
 *
 * <p>The read locks the profile of the caller and the changed profile until the end of the transaction of the use
 * case. Two administrators who revoke each other at the same time therefore run one after the other, and the second one
 * finds the role gone, before anything changes at the identity provider.</p>
 *
 * <p>A caller without a stored profile keeps the roles of the request, for example a technical client whose requests
 * resolve no profile: the verified token vouches for the roles, and no stored role was taken from such a caller. A
 * caller whose profile was deleted since the sign-in has no role left.</p>
 */
@Slf4j
final class CurrentCaller {
    private CurrentCaller() {
    }

    /**
     * Must run first in the transaction of the change, before the changed profile is read.
     *
     * @param caller    the caller of the request.
     * @param profileId the profile to change.
     * @param profiles  the profiles.
     * @return the caller with the roles that count now.
     */
    static SecurityCaller of(final SecurityCaller caller, final UUID profileId,
                             final UserProfilePersistencePort profiles) {
        if (caller.isAnonymous() || caller.roles().isEmpty()) {
            return caller;
        }
        // A request that names no profile may still belong to an identity with a stored one.
        UUID own = caller.profileId() != null ? caller.profileId()
                : profiles.findByIdentity(caller.issuer(), caller.subject()).map(UserProfile::getId).orElse(null);
        if (own == null) {
            log.debug("Caller without user profile; the roles of the request count.");
            return caller;
        }
        Set<String> roles = new TreeSet<>(caller.roles());
        roles.retainAll(profiles.lockAndReadRoles(own, profileId));
        if (roles.size() < caller.roles().size()) {
            log.info("The caller lost roles since the sign-in; they do not count. caller={}, profile={}", own,
                    profileId);
        }
        return new SecurityCaller(caller.profileId(), caller.issuer(), caller.subject(), roles);
    }
}
