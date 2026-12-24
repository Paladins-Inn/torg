/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.time.UserTimeZoneProvider;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * The time zone of a signed-in user of the web UI: the zone of the user profile (ADR-044, ADR-056). Anonymous visitors
 * and users without a profile have none, so the resolver of {@code torg-i18n} falls back to the zone of the browser
 * and then to UTC. The resolver asks once per request.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProfileTimeZoneProvider implements UserTimeZoneProvider {
    private final OperativeCallerFactory callers;
    private final UserProfileQuery profiles;

    @Override
    public Optional<String> timeZoneId(final HttpServletRequest request) {
        OperativeCaller caller = callers.from(SecurityContextHolder.getContext().getAuthentication());
        if (caller.isAnonymous()) {
            return Optional.empty();
        }
        try {
            return profiles.findOwn(caller).map(UserProfile::getTimeZone);
        } catch (RuntimeException failure) {
            // A page shows its times in the zone of the browser rather than failing on the profile.
            log.warn("Time zone of the user profile not read; the zone of the browser applies. reason={}",
                    failure.getMessage());
            return Optional.empty();
        }
    }
}
