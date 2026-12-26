/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The current state of the user profile of a web session (ADR-064). The login mapper fixes the roles and the profile of
 * a session at the login; a profile that is locked or closed later would keep them until the session ends. This check
 * reads the state of the profile again and gives the request of an inactive profile no role and an inactive profile
 * authority, so the application gives it no ownership either. It remembers the state of a profile for at most the
 * maximum age (default {@link #DEFAULT_MAX_AGE}), like {@link BearerTokenProfileResolver}, so a lock takes effect within
 * that time. It works without a shared session store: it changes the authentication of the request, never the session.
 * A missing profile changes nothing. A failed read keeps the last known state of the profile; without one, the request
 * counts as inactive (fail closed).
 */
@Slf4j
public class ProfileSessionState {
    /** The default number of remembered profiles. */
    public static final int DEFAULT_CAPACITY = 1024;
    /** The default time a remembered state counts. */
    public static final Duration DEFAULT_MAX_AGE = Duration.ofMinutes(1);
    private static final int INITIAL_TABLE_SIZE = 16;
    private static final float LOAD_FACTOR = 0.75f;

    private final UserProfileQuery query;
    private final SecurityCallerFactory callers;
    private final RoleCatalogue catalogue;
    private final Duration maxAge;
    private final Clock clock;
    private final Map<UUID, Remembered> known;

    /**
     * @param query     the queries of the user profiles.
     * @param callers   the factory of the callers, for the identity of the session.
     * @param catalogue the role catalogue, to recognize the role authorities.
     * @param maxAge    the time a remembered state counts; positive.
     * @param clock     the clock of the maximum age.
     */
    // Explicit constructor: it validates the maximum age and builds the bounded access-ordered map.
    public ProfileSessionState(final UserProfileQuery query, final SecurityCallerFactory callers,
                               final RoleCatalogue catalogue, final Duration maxAge, final Clock clock) {
        this.query = Objects.requireNonNull(query, "query");
        this.callers = Objects.requireNonNull(callers, "callers");
        this.catalogue = Objects.requireNonNull(catalogue, "catalogue");
        this.maxAge = Objects.requireNonNull(maxAge, "maxAge");
        this.clock = Objects.requireNonNull(clock, "clock");
        if (maxAge.isNegative() || maxAge.isZero()) {
            throw new IllegalArgumentException("The maximum age must be positive.");
        }
        this.known = Collections.synchronizedMap(new LinkedHashMap<>(INITIAL_TABLE_SIZE, LOAD_FACTOR, true) {
            @Override
            protected boolean removeEldestEntry(final Map.Entry<UUID, Remembered> eldest) {
                return size() > DEFAULT_CAPACITY;
            }
        });
    }

    /**
     * @param authentication the authentication of the request; may be {@code null}.
     * @return the same authentication, or for the OIDC session of a profile that is no longer active a copy without
     *         roles and with an inactive profile authority.
     */
    public Authentication current(final Authentication authentication) {
        if (!(authentication instanceof OAuth2AuthenticationToken session)) {
            return authentication;
        }
        Optional<UserProfileAuthority> profile = session.getAuthorities().stream()
                .filter(UserProfileAuthority.class::isInstance).map(UserProfileAuthority.class::cast)
                .filter(UserProfileAuthority::active).findFirst();
        if (profile.isEmpty() || active(profile.get().profileId(), session)) {
            return authentication;
        }
        List<GrantedAuthority> authorities = new ArrayList<>();
        for (GrantedAuthority authority : session.getAuthorities()) {
            if (authority instanceof UserProfileAuthority) {
                authorities.add(new UserProfileAuthority(profile.get().profileId(), false));
            } else if (catalogue.roleOfAuthority(authority.getAuthority()).isEmpty()) {
                authorities.add(authority);
            }
        }
        log.debug("Profile of the session not active; the request has no role. profile={}",
                profile.get().profileId());
        OAuth2AuthenticationToken inactive = new OAuth2AuthenticationToken(session.getPrincipal(), authorities,
                session.getAuthorizedClientRegistrationId());
        inactive.setDetails(session.getDetails());
        return inactive;
    }

    private boolean active(final UUID profileId, final Authentication session) {
        Instant now = clock.instant();
        Remembered remembered = known.get(profileId);
        if (remembered != null && now.isBefore(remembered.until())) {
            return remembered.active();
        }
        try {
            SecurityCaller caller = callers.from(session);
            Optional<UserProfile> found = query.findOwn(caller).filter(stored -> profileId.equals(stored.getId()));
            // A missing profile changes nothing: the session keeps what the login gave it.
            boolean active = found.map(UserProfile::isActive).orElse(true);
            known.put(profileId, new Remembered(active, now.plus(maxAge)));
            return active;
        } catch (RuntimeException failure) {
            // A failed read never upgrades a state: the last known state counts, and without one the request fails
            // closed. A request that cannot read the profiles would fail anyway.
            log.warn("State of the user profile of the session not readable; the last known state counts, otherwise "
                    + "the request has no role. exceptionClass={}", failure.getClass().getName());
            return remembered != null && remembered.active();
        }
    }

    /**
     * A remembered state.
     *
     * @param active whether the profile was active.
     * @param until  the end of its validity.
     */
    private record Remembered(boolean active, Instant until) {
    }
}
