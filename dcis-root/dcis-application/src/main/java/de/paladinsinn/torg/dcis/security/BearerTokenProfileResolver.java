/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.security;

import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Resolves the user profile of the user of a bearer token of the REST API, just in time (ADR-056): the first request
 * of a user creates the profile, and a request whose token carries another user name or other roles synchronizes it,
 * with the same rules as the login of the web UI. The REST API never writes roles to the identity provider, and the
 * roles of a request come from its token only.
 *
 * <p>The resolver remembers the profile of the identities it has synchronized, keyed by the whole identity of the
 * token: issuer, subject, user name, name, email address, and roles. A request with the same identity therefore
 * neither reads nor writes the database; a token with a changed identity synchronizes the profile again. The memory
 * holds at most {@value #DEFAULT_CAPACITY} identities by default and forgets the least recently used one first. It runs
 * in the thread of the request and starts no asynchronous work, so no security context has to be propagated.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Slf4j
public final class BearerTokenProfileResolver {
    /** The default number of identities the resolver remembers. */
    public static final int DEFAULT_CAPACITY = 1024;
    /** The initial table size of the memory (the default of the map). */
    private static final int INITIAL_TABLE_SIZE = 16;
    /** The load factor of the memory (the default of the map). */
    private static final float LOAD_FACTOR = 0.75f;

    private final UserProfileLogin login;
    private final Map<LoginIdentity, UUID> known;

    /**
     * @param login the use case of the sign-in.
     */
    // Explicit constructor: delegates to the main constructor with the default capacity.
    public BearerTokenProfileResolver(final UserProfileLogin login) {
        this(login, DEFAULT_CAPACITY);
    }

    /**
     * @param login    the use case of the sign-in.
     * @param capacity the number of identities the resolver remembers; at least one.
     */
    // Explicit constructor: it validates the capacity and builds the bounded access-ordered map, which Lombok cannot express.
    public BearerTokenProfileResolver(final UserProfileLogin login, final int capacity) {
        this.login = Objects.requireNonNull(login, "login");
        if (capacity < 1) {
            throw new IllegalArgumentException("The capacity must be at least 1.");
        }
        this.known = Collections.synchronizedMap(new LinkedHashMap<>(INITIAL_TABLE_SIZE, LOAD_FACTOR, true) {
            @Override
            protected boolean removeEldestEntry(final Map.Entry<LoginIdentity, UUID> eldest) {
                return size() > capacity;
            }
        });
    }

    /**
     * @param identity the verified identity of the bearer token.
     * @return the id of the user profile; empty if the profile could not be stored, then the request runs without
     *         a profile and owns nothing.
     * @throws OAuth2AuthenticationException with the error {@value UserProfileSyncAuthoritiesMapper#USER_NAME_TAKEN}
     *                                       if the user name belongs to the profile of another identity.
     */
    public Optional<UUID> resolve(final LoginIdentity identity) {
        UUID remembered = known.get(identity);
        if (remembered != null) {
            return Optional.of(remembered);
        }
        try {
            UUID result = login.signInWithBearerToken(identity).profileId();
            known.put(identity, result);
            log.debug("User profile of the bearer token resolved. profile={}", result);
            return Optional.of(result);
        } catch (UserNameTakenException taken) {
            // The same rule as at the login of the web UI: a second identity never takes over a user name (ADR-056).
            throw new OAuth2AuthenticationException(new OAuth2Error(UserProfileSyncAuthoritiesMapper.USER_NAME_TAKEN,
                    "The user name belongs to another account. Please contact an administrator.", null), taken);
        } catch (RuntimeException failure) {
            log.warn("User profile of the bearer token not synchronized; the request runs without a profile. "
                    + "reason={}", failure.getMessage());
            return Optional.empty();
        }
    }
}
