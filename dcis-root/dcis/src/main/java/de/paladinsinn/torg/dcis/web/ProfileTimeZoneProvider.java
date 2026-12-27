/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.time.UserTimeZoneProvider;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * The time zone of a signed-in user of the web UI: the zone of the user profile (ADR-044, ADR-056). Anonymous visitors
 * and users without a profile have none, so the resolver of {@code torg-i18n} falls back to the zone of the browser
 * and then to UTC. The resolver asks once per request, and {@link OwnProfiles} shares the profile that it reads with the
 * name in the sidebar.
 */
@Component
public class ProfileTimeZoneProvider implements UserTimeZoneProvider {
    private final OperativeCallerFactory callers;
    private final OwnProfiles own;

    /**
     * @param callers  the factory of the callers.
     * @param profiles the queries of the user profiles.
     */
    // Explicit constructor: it builds the reader that shares the profile of the request through a request attribute.
    public ProfileTimeZoneProvider(final OperativeCallerFactory callers, final UserProfileQuery profiles) {
        this.callers = callers;
        this.own = new OwnProfiles(profiles);
    }

    @Override
    public Optional<String> timeZoneId(final HttpServletRequest request) {
        return own.find(request, callers.from(SecurityContextHolder.getContext().getAuthentication()))
                .map(UserProfile::getTimeZone);
    }
}
