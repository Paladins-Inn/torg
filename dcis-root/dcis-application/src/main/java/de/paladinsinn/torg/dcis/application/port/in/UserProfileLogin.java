/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;



/**
 * Driving port: the start of a session of the web UI and the first use of the REST API with a bearer token (ADR-056).
 * The sign-in creates the profile of a new user and synchronizes the roles and the user name of a known user. The
 * identity provider leads: the profile takes exactly the roles of the login; only the web login that creates a
 * profile adds the role {@code HANDLER}.
 */
public interface UserProfileLogin {
    /**
     * Creates or updates the profile of the user who signs in to the web UI.
     *
     * <ul>
     *     <li>A new user gets a profile with the name, the email address, and the roles of the login plus
     *     {@code HANDLER}, in the time zone of the browser of the login, or UTC if it is unknown (ADR-044).</li>
     *     <li>A known user gets the roles and the user name of the login; name, email address, visibility, and
     *     blacklist stay. A deactivated profile stays deactivated.</li>
     *     <li>A change writes a history entry. A login without changes writes none.</li>
     *     <li>If the login that creates the profile lacks {@code HANDLER}, the identity provider is asked to add it,
     *     and only it; a failure of that request only logs a warning. A later login never asks again, so a user who
     *     removed the role keeps it removed. The login never writes other roles to the identity provider.</li>
     *     <li>A user name that belongs to the profile of another identity refuses the login.</li>
     * </ul>
     *
     * @param identity the verified identity of the login.
     * @return the profile and its roles: the roles of the login known to the DCIS, plus {@code HANDLER} for a new
     *         profile.
     * @throws UserNameTakenException if the user name belongs to the profile of another identity.
     */
    SignedIn signIn(LoginIdentity identity);

    /**
     * Creates or updates the profile of the user of a bearer token of the REST API, just in time, with the same rules
     * as {@link #signIn(LoginIdentity)}, but without any request to the identity provider: the REST API never writes
     * roles to the identity provider, and a new profile gets exactly the roles of the token and the time zone UTC.
     *
     * @param identity the verified identity of the bearer token.
     * @return the profile and its roles.
     * @throws UserNameTakenException if the user name belongs to the profile of another identity.
     */
    SignedIn signInWithBearerToken(LoginIdentity identity);
}
