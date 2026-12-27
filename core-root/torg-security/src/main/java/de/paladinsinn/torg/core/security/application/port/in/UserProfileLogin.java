/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

/**
 * Driving port: the start of a session with OpenID Connect and the first use of a bearer token (ADR-056, ADR-064). The
 * login creates the profile of a new user and synchronizes the roles and the user name of a known user. The identity
 * provider leads: the profile takes exactly the roles of the login. A closed account changes nothing and signs in
 * inactive; a locked profile takes the roles but signs in inactive.
 */
public interface UserProfileLogin {
    /**
     * Creates or updates the profile of a user who signs in to the web UI and records the role check of the API keys.
     *
     * @param identity the verified identity of the login.
     * @return the profile, its roles, and whether it is active.
     * @throws UserNameTakenException if the user name belongs to the profile of another identity.
     */
    SignedIn signIn(LoginIdentity identity);

    /**
     * Creates or updates the profile of the user of a bearer token with the rules of {@link #signIn(LoginIdentity)};
     * new profiles get the time zone UTC, and the role check of the API keys is not recorded. A token that was not
     * issued after the last change of the profile (with a clock skew of one minute) changes nothing in the profile: it
     * cannot bring back a revoked role. Its roles then count only as far as the profile holds them.
     *
     * @param identity the verified identity of the bearer token.
     * @return the profile, the roles that count for the token, and whether the profile is active.
     * @throws UserNameTakenException if the user name belongs to the profile of another identity.
     */
    SignedIn signInWithBearerToken(LoginIdentity identity);
}
