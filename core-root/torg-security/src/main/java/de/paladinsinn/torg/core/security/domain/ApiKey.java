/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * An API key of a user profile (ADR-061, ADR-064): a request with the key works with the roles of the key that the
 * owner still holds. A profile has any number of keys.
 *
 * <p>The key stores no secret: only the digest of the whole key and the prefix {@code <marker><id>}. The owner gives
 * each key a description, its roles (a subset of the own roles, maybe none), and an expiry within the maximum lifetime
 * of these roles ({@link ApiKeyLifetime}). An admin limits the requests of a key per minute; {@link #UNLIMITED} by
 * default. The time of the last use changes at most once per {@link #LAST_USED_RESOLUTION}.</p>
 *
 * <p>Immutable; state changes return modified copies. Revoking deletes the key.</p>
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "ownerProfileId", "prefix", "digestKeyId", "roles", "expires", "rateLimit"})
public class ApiKey {
    /** The most characters of the description. */
    public static final int MAX_DESCRIPTION_LENGTH = 200;
    /** The time of the last use changes at most once in this period. */
    public static final Duration LAST_USED_RESOLUTION = Duration.ofMinutes(1);
    /** The rate limit of a key without a limit. */
    public static final int UNLIMITED = -1;
    /** The highest rate limit in requests per minute. */
    public static final int MAX_RATE_LIMIT = 100_000;

    private final UUID id;
    /** The version of the stored key for optimistic locking; {@code null} for a new key. */
    private final Long version;
    private final Instant created;
    private final Instant modified;
    /** The user profile whose permissions the key carries. */
    private final UUID ownerProfileId;
    /** The prefix {@code <marker><id>}: no secret. */
    private final String prefix;
    /** The digest of the whole key, 64 lowercase hexadecimal digits. */
    private final String secretHash;
    /** The id of the server key of the digest. */
    private final String digestKeyId;
    /** What the owner uses the key for. */
    private final String description;
    /** The roles of the key. */
    private final Set<String> roles;
    /** The key is valid until this time. */
    private final Instant expires;
    /** The time of the last use; {@code null} if never used. */
    private final Instant lastUsed;
    /** The most requests per minute; {@link #UNLIMITED} (or any value below one) for no limit. */
    private final int rateLimit;

    /**
     * Creates a key without a rate limit.
     *
     * @param id             the id of the new key.
     * @param ownerProfileId the profile whose permissions the key carries.
     * @param secret         the new key in plain text; the key keeps only its prefix and its digest.
     * @param digest         the digest of the stored keys.
     * @param description    what the owner uses the key for; stripped.
     * @param roles          the roles; {@code null} for none.
     * @param expires        the end of the validity.
     * @param clock          the clock.
     * @return a new, not yet persisted key.
     */
    @SuppressWarnings("java:S107") // the data of a new key; a parameter object would only repeat them
    public static ApiKey issue(final UUID id, final UUID ownerProfileId, final ApiKeySecret secret,
                               final SecretDigest digest, final String description, final Collection<String> roles,
                               final Instant expires, final Clock clock) {
        Instant now = clock.instant();
        SecretDigest.Digest computed = digest.digest(secret.value());
        return ApiKey.builder()
                .id(id)
                .ownerProfileId(ownerProfileId)
                .prefix(secret.prefix())
                .secretHash(computed.value())
                .digestKeyId(computed.keyId())
                .description(strip(description))
                .roles(sorted(roles))
                .expires(expires)
                .rateLimit(UNLIMITED)
                .created(now)
                .modified(now)
                .build();
    }

    /**
     * @return the roles, sorted; never {@code null}.
     */
    public Set<String> getRoles() {
        return Collections.unmodifiableSet(sorted(roles));
    }

    /**
     * @param ownerRoles the current, verified roles of the owner; may be {@code null}.
     * @return the roles of a request with the key: the roles of the key that the owner still holds.
     */
    public Set<String> effectiveRoles(final Collection<String> ownerRoles) {
        Set<String> result = sorted(roles);
        result.retainAll(ownerRoles == null ? Set.of() : ownerRoles);
        return Collections.unmodifiableSet(result);
    }

    /**
     * @param now the current time.
     * @return {@code true} if the time has reached the expiry.
     */
    public boolean isExpired(final Instant now) {
        return !now.isBefore(expires);
    }

    /**
     * @return {@code true} if the key has a rate limit: at least one request per minute.
     */
    public boolean isRateLimited() {
        return rateLimit > 0;
    }

    /**
     * @param presented the key that a client sent.
     * @param digest    the digest of the stored keys.
     * @return {@code true} if the presented key is this key; the digests are compared in constant time.
     */
    public boolean matches(final ApiKeySecret presented, final SecretDigest digest) {
        return presented.prefix().equals(prefix) && digest.matches(presented.value(), digestKeyId, secretHash);
    }

    /**
     * @param newDescription what the owner uses the key for; stripped.
     * @param newRoles       the roles; {@code null} for none.
     * @param newExpires     the end of the validity.
     * @param clock          the clock.
     * @return the changed copy.
     */
    public ApiKey withDetails(final String newDescription, final Collection<String> newRoles,
                              final Instant newExpires, final Clock clock) {
        return toBuilder().description(strip(newDescription)).roles(sorted(newRoles)).expires(newExpires)
                .modified(clock.instant()).build();
    }

    /**
     * @param newRateLimit the most requests per minute; {@link #UNLIMITED} for no limit.
     * @param clock        the clock.
     * @return the changed copy.
     */
    public ApiKey withRateLimit(final int newRateLimit, final Clock clock) {
        return toBuilder().rateLimit(newRateLimit).modified(clock.instant()).build();
    }

    /**
     * @param now the time of a use.
     * @return {@code true} if the use changes the stored time of the last use.
     */
    public boolean needsUsageUpdate(final Instant now) {
        return lastUsed == null || !lastUsed.plus(LAST_USED_RESOLUTION).isAfter(now);
    }

    /**
     * @param now the time of the use.
     * @return the copy with the time of the last use.
     */
    public ApiKey usedAt(final Instant now) {
        return toBuilder().lastUsed(now).build();
    }

    private static String strip(final String text) {
        return text == null ? null : text.strip();
    }

    private static Set<String> sorted(final Collection<String> source) {
        Set<String> result = new TreeSet<>();
        if (source != null) {
            source.stream().filter(Objects::nonNull).forEach(result::add);
        }
        return result;
    }
}
