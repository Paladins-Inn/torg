/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.profile;

import de.paladinsinn.torg.core.i18n.time.UserTimeZoneProvider;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.web.OwnProfiles;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Optional;

/**
 * The time zone of a signed-in user of the web UI: the zone of the user profile (ADR-044, ADR-064). Anonymous visitors
 * and readers who signed in with the DriveThruRPG key have no profile, so the resolver of {@code torg-i18n} falls back
 * to the zone of the browser and then to UTC. The resolver asks once per request, and {@link OwnProfiles} shares the
 * profile that it reads with the name on the profile button.
 */
public class ProfileTimeZoneProvider implements UserTimeZoneProvider {
    private final OwnProfiles own;

    /**
     * @param callers  the factory of the callers.
     * @param profiles the queries of the user profiles.
     */
    // Explicit constructor: it builds the reader that shares the profile of the request through a request attribute.
    public ProfileTimeZoneProvider(final SecurityCallerFactory callers, final UserProfileQuery profiles) {
        this.own = new OwnProfiles(callers, profiles);
    }

    @Override
    public Optional<String> timeZoneId(final HttpServletRequest request) {
        return own.find(request).map(UserProfile::getTimeZone);
    }
}
