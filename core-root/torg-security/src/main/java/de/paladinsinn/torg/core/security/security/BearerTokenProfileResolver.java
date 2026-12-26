/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Resolves the user profile of the user of a bearer token, just in time (ADR-056, ADR-064): the first request of a user
 * creates the profile, and a request whose token carries another user name or other roles synchronizes it, with the
 * rules of the login of the web UI ({@link UserProfileLogin#signInWithBearerToken(LoginIdentity)}). The REST API never
 * writes roles to the identity provider.
 *
 * <p>The resolver remembers the result for the whole identity of the token (issuer, subject, user name, name, email
 * address, and roles), so a repeated request neither reads nor writes the database. A remembered result counts for
 * at most the maximum age (default {@link #DEFAULT_MAX_AGE}), so a lock of the profile takes effect within that time.
 * The memory holds at most {@value #DEFAULT_CAPACITY} identities by default and forgets the least recently used one
 * first. It runs in the thread of the request and starts no asynchronous work.</p>
 */
@Slf4j
public class BearerTokenProfileResolver {
    /** The default number of identities the resolver remembers. */
    public static final int DEFAULT_CAPACITY = 1024;
    /** The default time a remembered result counts. */
    public static final Duration DEFAULT_MAX_AGE = Duration.ofMinutes(1);
    private static final int INITIAL_TABLE_SIZE = 16;
    private static final float LOAD_FACTOR = 0.75f;

    private final UserProfileLogin login;
    private final Duration maxAge;
    private final Clock clock;
    private final Map<LoginIdentity, Remembered> known;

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
    // Explicit constructor: it validates the capacity and builds the bounded access-ordered map.
    public BearerTokenProfileResolver(final UserProfileLogin login, final int capacity, final Duration maxAge,
                                      final Clock clock) {
        this.login = Objects.requireNonNull(login, "login");
        this.maxAge = Objects.requireNonNull(maxAge, "maxAge");
        this.clock = Objects.requireNonNull(clock, "clock");
        if (capacity < 1) {
            throw new IllegalArgumentException("The capacity must be at least 1.");
        }
        if (maxAge.isNegative() || maxAge.isZero()) {
            throw new IllegalArgumentException("The maximum age must be positive.");
        }
        this.known = Collections.synchronizedMap(new LinkedHashMap<>(INITIAL_TABLE_SIZE, LOAD_FACTOR, true) {
            @Override
            protected boolean removeEldestEntry(final Map.Entry<LoginIdentity, Remembered> eldest) {
                return size() > capacity;
            }
        });
    }

    /**
     * @param identity the verified identity of the bearer token.
     * @return the profile with its roles and whether it is active; empty if the profile could not be stored, then
     *         the request runs without a profile and owns nothing.
     * @throws org.springframework.security.oauth2.core.OAuth2AuthenticationException with the error
     *         {@value UserProfileLoginAuthoritiesMapper#USER_NAME_TAKEN} if the user name belongs to the profile of
     *         another identity.
     */
    public Optional<SignedIn> resolve(final LoginIdentity identity) {
        Instant now = clock.instant();
        Remembered remembered = known.get(identity);
        if (remembered != null && now.isBefore(remembered.until())) {
            return Optional.of(remembered.signedIn());
        }
        try {
            SignedIn result = login.signInWithBearerToken(identity);
            known.put(identity, new Remembered(result, now.plus(maxAge)));
            log.debug("User profile of the bearer token resolved. profile={}", result.profileId());
            return Optional.of(result);
        } catch (UserNameTakenException taken) {
            // The same rule as at the login of the web UI: a second identity never takes over a user name (ADR-056).
            throw UserProfileLoginAuthoritiesMapper.userNameTaken(taken);
        } catch (RuntimeException failure) {
            log.warn("User profile of the bearer token not synchronized; the request runs without a profile. "
                    + "reason={}", failure.getMessage());
            return Optional.empty();
        }
    }

    /**
     * A remembered result.
     *
     * @param signedIn the result of the sign-in.
     * @param until    the end of its validity.
     */
    private record Remembered(SignedIn signedIn, Instant until) {
    }
}
