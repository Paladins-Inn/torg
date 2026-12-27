/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

/**
 * The own profile of the caller in the current request, for the name in the sidebar and for the time zone (ADR-044,
 * ADR-056), through the profile port of the DCIS. The profile is read at most once per request and caller and never kept
 * longer, so a changed name shows on the next page of every session and on every replica. The caller comes from the
 * security context, never from the request. Locked and closed profiles are found too.
 */
@Slf4j
@RequiredArgsConstructor
final class OwnProfiles {
    private static final String ATTRIBUTE = OwnProfiles.class.getName();

    private final UserProfileQuery profiles;

    /**
     * @param request the current request.
     * @param caller  the caller of the request.
     * @return the own profile; empty for an anonymous caller, for a caller without a profile, and if the profile cannot
     *         be read: a page renders without it then.
     */
    Optional<UserProfile> find(final HttpServletRequest request, final OperativeCaller caller) {
        if (caller.isAnonymous()) {
            return Optional.empty();
        }
        if (request.getAttribute(ATTRIBUTE) instanceof Found found && found.caller().equals(caller)) {
            return Optional.ofNullable(found.profile());
        }
        Optional<UserProfile> own = read(caller);
        request.setAttribute(ATTRIBUTE, new Found(caller, own.orElse(null)));
        return own;
    }

    /**
     * @param request the current request.
     * @param caller  the caller of the request.
     * @return the name of the own profile; its user name if the name is blank, and the name of the login without a
     *         profile.
     */
    String displayName(final HttpServletRequest request, final OperativeCaller caller) {
        return find(request, caller).map(own -> own.getName() == null || own.getName().isBlank() ? own.getUserName()
                : own.getName()).orElse(caller.name());
    }

    private Optional<UserProfile> read(final OperativeCaller caller) {
        try {
            return profiles.findOwn(caller);
        } catch (RuntimeException failure) {
            log.warn("Own user profile not read; the page renders without it. profile={}, exceptionClass={}",
                    caller.logId(), failure.getClass().getName());
            return Optional.empty();
        }
    }

    private record Found(OperativeCaller caller, UserProfile profile) {
    }
}
