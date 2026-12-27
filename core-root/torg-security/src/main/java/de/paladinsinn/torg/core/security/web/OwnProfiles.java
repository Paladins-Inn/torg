/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * The own profile of the signed-in user in the current request of the web UI (ADR-064), for example for the name on the
 * profile button and for the time zone. The profile is read at most once per request and caller and never kept longer,
 * so a changed name shows on the next page of every session and on every replica. The caller comes from the security
 * context only, never from the request. Locked and closed profiles are found too, as on the profile pages.
 */
@Slf4j
@RequiredArgsConstructor
public class OwnProfiles {
    private static final String ATTRIBUTE = OwnProfiles.class.getName();

    private final SecurityCallerFactory callers;
    private final UserProfileQuery profiles;

    /**
     * @param request the current request.
     * @return the own profile; empty for an anonymous caller, for a caller without a profile, and if the profile cannot
     *         be read: a page renders without it then.
     */
    public Optional<UserProfile> find(final HttpServletRequest request) {
        SecurityCaller caller = callers.from(SecurityContextHolder.getContext().getAuthentication());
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
     * @param request  the current request.
     * @param fallback the name of the sign-in, for example the {@code preferred_username}.
     * @return the name of the own profile; its user name if the name is blank, and the fallback without a profile.
     */
    public String displayName(final HttpServletRequest request, final String fallback) {
        return find(request).map(own -> own.getName() == null || own.getName().isBlank() ? own.getUserName()
                : own.getName()).orElse(fallback);
    }

    private Optional<UserProfile> read(final SecurityCaller caller) {
        try {
            return profiles.findOwn(caller);
        } catch (RuntimeException failure) {
            log.warn("Own user profile not read; the page renders without it. profile={}, exceptionClass={}",
                    caller.logId(), failure.getClass().getName());
            return Optional.empty();
        }
    }

    private record Found(SecurityCaller caller, UserProfile profile) {
    }
}
