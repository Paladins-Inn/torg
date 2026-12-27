/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Resolves the user profile of the user of a bearer token, just in time (ADR-056, ADR-064): the first request of a user
 * creates the profile, and a request whose token carries another user name or other roles synchronizes it, with the
 * rules of the login of the web UI ({@link UserProfileLogin#signInWithBearerToken(LoginIdentity)}). The REST API never
 * writes roles to the identity provider.
 *
 * <p>The resolver remembers the result for the whole identity of the token (issuer, subject, user name, name, email
 * address, roles, and time of issue), so a repeated request neither reads nor writes the database. A remembered result
 * counts for at most the maximum age (default {@link #DEFAULT_MAX_AGE}), so a lock of the profile and a revoked role
 * take effect within that time.
 * The memory holds at most {@value #DEFAULT_CAPACITY} identities by default and forgets the least recently used one
 * first. It runs in the thread of the request and starts no asynchronous work.</p>
 *
 * <p>If the profile cannot be read or stored, the last known result of the user counts, also for another token of the
 * user: an active one only within the failure grace after it was read (default {@link #DEFAULT_FAILURE_GRACE}), an
 * inactive one at any age, because it only denies. Otherwise the request is refused (fail closed,
 * {@link ProfileUnavailableException}). This is the rule of {@link ProfileSessionState}.</p>
 */
@Slf4j
public class BearerTokenProfileResolver {
    /** The default number of identities the resolver remembers. */
    public static final int DEFAULT_CAPACITY = 1024;
    /** The default time a remembered result counts. */
    public static final Duration DEFAULT_MAX_AGE = Duration.ofMinutes(1);
    /** The default time after the last successful read in which an active result counts during a failure. */
    public static final Duration DEFAULT_FAILURE_GRACE = ProfileSessionState.DEFAULT_FAILURE_GRACE;
    private static final int INITIAL_TABLE_SIZE = 16;
    private static final float LOAD_FACTOR = 0.75f;

    private final UserProfileLogin login;
    private final Duration maxAge;
    private final Duration failureGrace;
    private final Clock clock;
    private final Map<LoginIdentity, Remembered> known;
    /** The last result of each user, by issuer and subject, for a failure. */
    private final Map<UserProfile.Identity, Remembered> last;
    private final ProfileReads reads = new ProfileReads();

    /**
     * @param login the use case of the sign-in.
     * @param clock the clock of the maximum age.
     */
    public BearerTokenProfileResolver(final UserProfileLogin login, final Clock clock) {
        this(login, DEFAULT_CAPACITY, DEFAULT_MAX_AGE, clock);
    }

    /**
     * @param login    the use case of the sign-in.
     * @param capacity the number of identities the resolver remembers; at least one.
     * @param maxAge   the time a remembered result counts; positive.
     * @param clock    the clock of the maximum age.
     */
    public BearerTokenProfileResolver(final UserProfileLogin login, final int capacity, final Duration maxAge,
                                      final Clock clock) {
        this(login, capacity, maxAge, DEFAULT_FAILURE_GRACE, clock);
    }

    /**
     * @param login        the use case of the sign-in.
     * @param capacity     the number of identities the resolver remembers; at least one.
     * @param maxAge       the time a remembered result counts; positive.
     * @param failureGrace the time after the last successful read in which an active result counts during a failure; not
     *                     negative.
     * @param clock        the clock of the maximum age and the grace.
     */
    // Explicit constructor: it validates the capacity and builds the bounded access-ordered map.
    public BearerTokenProfileResolver(final UserProfileLogin login, final int capacity, final Duration maxAge,
                                      final Duration failureGrace, final Clock clock) {
        this.login = Objects.requireNonNull(login, "login");
        this.maxAge = Objects.requireNonNull(maxAge, "maxAge");
        this.failureGrace = Objects.requireNonNull(failureGrace, "failureGrace");
        this.clock = Objects.requireNonNull(clock, "clock");
        if (capacity < 1) {
            throw new IllegalArgumentException("The capacity must be at least 1.");
        }
        if (maxAge.isNegative() || maxAge.isZero()) {
            throw new IllegalArgumentException("The maximum age must be positive.");
        }
        if (failureGrace.isNegative()) {
            throw new IllegalArgumentException("The failure grace must not be negative.");
        }
        this.known = bounded(capacity);
        this.last = bounded(capacity);
    }

    private static <K, V> Map<K, V> bounded(final int capacity) {
        return Collections.synchronizedMap(new LinkedHashMap<>(INITIAL_TABLE_SIZE, LOAD_FACTOR, true) {
            @Override
            protected boolean removeEldestEntry(final Map.Entry<K, V> eldest) {
                return size() > capacity;
            }
        });
    }

    /**
     * Forgets the results of a profile that changed, so the next request reads it again.
     *
     * @param profileId the id of the profile.
     */
    public void forget(final UUID profileId) {
        reads.forget(() -> {
            known.values().removeIf(remembered -> profileId.equals(remembered.signedIn().profileId()));
            last.values().removeIf(remembered -> profileId.equals(remembered.signedIn().profileId()));
        });
    }

    /**
     * @param identity the verified identity of the bearer token.
     * @return the profile with the roles that count for the token and whether it is active; if the profile is not
     *         available, the last known result of the user that still counts, with the roles that the token also has.
     * @throws ProfileUnavailableException if the profile is not available and no earlier result counts.
     * @throws org.springframework.security.oauth2.core.OAuth2AuthenticationException with the error
     *         {@value UserProfileLoginAuthoritiesMapper#USER_NAME_TAKEN} if the user name belongs to the profile of
     *         another identity.
     */
    public SignedIn resolve(final LoginIdentity identity) {
        Instant now = clock.instant();
        UserProfile.Identity user = new UserProfile.Identity(identity.issuer(), identity.subject());
        Remembered remembered = known.get(identity);
        if (remembered != null && now.isBefore(remembered.read().plus(maxAge))) {
            return remembered.signedIn();
        }
        try {
            SignedIn result = reads.read(() -> SignInAttempts.signIn(() -> login.signInWithBearerToken(identity)),
                    signedIn -> {
                        Remembered read = new Remembered(signedIn, now);
                        last.put(user, read);
                        known.put(identity, read);
                    });
            log.debug("User profile of the bearer token resolved. profile={}", result.profileId());
            return result;
        } catch (UserNameTakenException taken) {
            // The same rule as at the login of the web UI: a second identity never takes over a user name (ADR-056).
            throw UserProfileLoginAuthoritiesMapper.userNameTaken(taken);
        } catch (RuntimeException failure) {
            Remembered earlier = last.get(user);
            boolean counts = earlier != null
                    && (!earlier.signedIn().active() || now.isBefore(earlier.read().plus(failureGrace)));
            log.warn("User profile of the bearer token not available; a recent result counts, otherwise the request is "
                    + "refused. recent={}, exceptionClass={}", counts, failure.getClass().getName());
            if (!counts) {
                throw new ProfileUnavailableException();
            }
            SignedIn result = earlier.signedIn();
            Set<String> roles = new HashSet<>(identity.roles());
            roles.retainAll(result.roles());
            return new SignedIn(result.profileId(), roles, result.active());
        }
    }

    /**
     * A remembered result.
     *
     * @param signedIn the result of the sign-in.
     * @param read     the time of the read.
     */
    private record Remembered(SignedIn signedIn, Instant read) {
    }
}
