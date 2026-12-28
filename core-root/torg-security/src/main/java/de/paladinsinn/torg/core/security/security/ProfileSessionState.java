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
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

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
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The current state of the user profile of a web session (ADR-064). The login mapper fixes the roles and the profile of
 * a session at the login; a profile that is locked or closed later, or that loses a role, would keep them until the
 * session ends. This check reads the state of the profile again:
 * <ul>
 *     <li>The request of an inactive profile gets no role and an inactive profile authority, so the application gives it
 *     no ownership either.</li>
 *     <li>The request of an active profile loses every role authority whose role the stored profile no longer holds. It
 *     never gets a role that the session does not have: a role granted later needs a new login.</li>
 *     <li>An authority that is no role of the catalogue stays, for example the reader ownership of a publication.</li>
 * </ul>
 * <p>The check remembers the state of a profile for at most the maximum age (default {@link #DEFAULT_MAX_AGE}), like
 * {@link BearerTokenProfileResolver}, so a change takes effect within that time. It works without a shared session
 * store: it changes the authentication of the request, never the session. A missing profile changes nothing. After a
 * failed read, a remembered active state counts only within the failure grace after its last successful read (default
 * {@link #DEFAULT_FAILURE_GRACE}), and a remembered inactive state at any age, because it only denies. Otherwise the
 * request counts as inactive (fail closed).</p>
 */
@Slf4j
public class ProfileSessionState {
    /** The default number of remembered profiles. */
    public static final int DEFAULT_CAPACITY = 1024;
    /** The default time a remembered state counts. */
    public static final Duration DEFAULT_MAX_AGE = Duration.ofMinutes(1);
    /** The default time after the last successful read in which a remembered active state counts during a failure. */
    public static final Duration DEFAULT_FAILURE_GRACE = Duration.ofMinutes(5);
    /**
     * The time after a login in which a remembered state takes no role away without a new read: the state may be older
     * than the roles of this login, for example a role that was granted right before it.
     */
    static final Duration LOGIN_SETTLES = Duration.ofSeconds(10);
    private static final int INITIAL_TABLE_SIZE = 16;
    private static final float LOAD_FACTOR = 0.75f;

    private final UserProfileQuery query;
    private final SecurityCallerFactory callers;
    private final RoleCatalogue catalogue;
    private final Duration maxAge;
    private final Duration failureGrace;
    private final Clock clock;
    private final Map<UUID, Remembered> known;
    private final ProfileReads reads = new ProfileReads();

    /**
     * @param query     the queries of the user profiles.
     * @param callers   the factory of the callers, for the identity of the session.
     * @param catalogue the role catalogue, to recognize the role authorities.
     * @param maxAge    the time a remembered state counts; positive.
     * @param clock     the clock of the maximum age.
     */
    public ProfileSessionState(final UserProfileQuery query, final SecurityCallerFactory callers,
                               final RoleCatalogue catalogue, final Duration maxAge, final Clock clock) {
        this(query, callers, catalogue, maxAge, DEFAULT_FAILURE_GRACE, clock);
    }

    /**
     * @param query        the queries of the user profiles.
     * @param callers      the factory of the callers, for the identity of the session.
     * @param catalogue    the role catalogue, to recognize the role authorities.
     * @param maxAge       the time a remembered state counts; positive.
     * @param failureGrace the time after the last successful read in which a remembered active state counts during a
     *                     failure; not negative.
     * @param clock        the clock of the maximum age and the grace.
     */
    // Explicit constructor: it validates the maximum age and builds the bounded access-ordered map.
    public ProfileSessionState(final UserProfileQuery query, final SecurityCallerFactory callers,
                               final RoleCatalogue catalogue, final Duration maxAge, final Duration failureGrace,
                               final Clock clock) {
        this.query = Objects.requireNonNull(query, "query");
        this.callers = Objects.requireNonNull(callers, "callers");
        this.catalogue = Objects.requireNonNull(catalogue, "catalogue");
        this.maxAge = Objects.requireNonNull(maxAge, "maxAge");
        this.failureGrace = Objects.requireNonNull(failureGrace, "failureGrace");
        this.clock = Objects.requireNonNull(clock, "clock");
        if (maxAge.isNegative() || maxAge.isZero()) {
            throw new IllegalArgumentException("The maximum age must be positive.");
        }
        if (failureGrace.isNegative()) {
            throw new IllegalArgumentException("The failure grace must not be negative.");
        }
        this.known = Collections.synchronizedMap(new LinkedHashMap<>(INITIAL_TABLE_SIZE, LOAD_FACTOR, true) {
            @Override
            protected boolean removeEldestEntry(final Map.Entry<UUID, Remembered> eldest) {
                return size() > DEFAULT_CAPACITY;
            }
        });
    }

    /**
     * Forgets the state of a profile that changed, so the next request reads it again.
     *
     * @param profileId the id of the profile.
     */
    public void forget(final UUID profileId) {
        reads.forget(() -> known.remove(profileId));
    }

    /**
     * @param authentication the authentication of the request; may be {@code null}.
     * @return the same authentication, or for an OIDC session a copy without the roles that its profile no longer
     *         holds; if the profile is no longer active, without every role and with an inactive profile authority.
     */
    public Authentication current(final Authentication authentication) {
        if (!(authentication instanceof OAuth2AuthenticationToken session)) {
            return authentication;
        }
        Optional<UserProfileAuthority> profile = session.getAuthorities().stream()
                .filter(UserProfileAuthority.class::isInstance).map(UserProfileAuthority.class::cast)
                .filter(UserProfileAuthority::active).findFirst();
        if (profile.isEmpty()) {
            return authentication;
        }
        UUID profileId = profile.get().profileId();
        State state = state(profileId, session);
        if (state.active() && !takesRolesFrom(session, state)) {
            return authentication;
        }
        List<GrantedAuthority> authorities = new ArrayList<>();
        for (GrantedAuthority authority : session.getAuthorities()) {
            if (authority instanceof UserProfileAuthority) {
                authorities.add(new UserProfileAuthority(profileId, state.active()));
            } else if (keeps(state, authority)) {
                authorities.add(authority);
            }
        }
        log.debug("Profile of the session changed; the request has fewer roles. profile={}, active={}", profileId,
                state.active());
        OAuth2AuthenticationToken current = new OAuth2AuthenticationToken(session.getPrincipal(), authorities,
                session.getAuthorizedClientRegistrationId());
        current.setDetails(session.getDetails());
        return current;
    }

    /** An authority stays if it is no role, or if the profile still holds exactly this role. */
    private boolean keeps(final State state, final GrantedAuthority authority) {
        return state.unchanged() || catalogue.roleOfAuthority(authority.getAuthority()).isEmpty()
                || state.authorities().contains(authority.getAuthority());
    }

    private boolean takesRolesFrom(final Authentication session, final State state) {
        return !session.getAuthorities().stream().allMatch(authority -> keeps(state, authority));
    }

    private State state(final UUID profileId, final OAuth2AuthenticationToken session) {
        Instant now = clock.instant();
        Remembered remembered = known.get(profileId);
        if (remembered != null && now.isBefore(remembered.read().plus(maxAge)) && !outdated(remembered, session)) {
            return remembered.state();
        }
        try {
            SecurityCaller caller = callers.from(session);
            // A missing profile changes nothing: the session keeps what the login gave it.
            return reads.read(() -> query.findOwn(caller).filter(stored -> profileId.equals(stored.getId()))
                    .map(this::stateOf).orElse(State.UNCHANGED_STATE),
                    state -> known.put(profileId, new Remembered(state, now)));
        } catch (RuntimeException failure) {
            // A failed read never upgrades a state: an active state counts for a short time only, an inactive one at any
            // age, and without either the request fails closed.
            // Looked up again: the profile may have changed during the read, and its state is forgotten then.
            Remembered last = known.get(profileId);
            boolean counts = last != null && now.isBefore(last.read().plus(failureGrace));
            log.warn("State of the user profile of the session not readable; a recent state counts, otherwise the "
                    + "request has no role. recent={}, exceptionClass={}", counts, failure.getClass().getName());
            return counts ? last.state() : State.INACTIVE;
        }
    }

    private State stateOf(final UserProfile stored) {
        if (!stored.isActive()) {
            return State.INACTIVE;
        }
        return new State(true, false, catalogue.knownOf(stored.getRoles()).stream().map(catalogue::authorityOf)
                .collect(Collectors.toUnmodifiableSet()));
    }

    /** Whether the state was read before the login of the session settled and would take a role of this login away. */
    private boolean outdated(final Remembered remembered, final OAuth2AuthenticationToken session) {
        return remembered.state().active() && takesRolesFrom(session, remembered.state())
                && session.getPrincipal() instanceof OidcUser user && user.getIdToken().getIssuedAt() != null
                && remembered.read().isBefore(user.getIdToken().getIssuedAt().plus(LOGIN_SETTLES));
    }

    /**
     * The state of a profile.
     *
     * @param active      whether the profile is active.
     * @param unchanged   whether the session keeps what the login gave it, because the profile is missing.
     * @param authorities the authorities of the roles that the profile holds.
     */
    private record State(boolean active, boolean unchanged, Set<String> authorities) {
        private static final State UNCHANGED_STATE = new State(true, true, Set.of());
        private static final State INACTIVE = new State(false, false, Set.of());
    }

    /**
     * A remembered state.
     *
     * @param state the state.
     * @param read  the time of the read.
     */
    private record Remembered(State state, Instant read) {
    }
}
