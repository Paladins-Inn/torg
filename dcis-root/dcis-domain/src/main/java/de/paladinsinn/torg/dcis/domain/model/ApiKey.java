/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * An API key of a user profile (ADR-061): a request to the REST API that carries the key works with the roles of the
 * key, as far as the owner of the profile still holds them. A profile has any number of keys.
 *
 * <p>The key stores no secret: only the digest of the whole key ({@code secretHash}, {@link ApiKeyDigest}) and the
 * prefix {@code dcis_<id>}, which identifies the key in lists and lookups ({@link ApiKeySecret}). The owner gives each
 * key a description, its roles (a subset of the own roles, maybe none), and an expiry within the maximum lifetime of
 * these roles ({@link ApiKeyLifetime}). A key of the first version may have no expiry: it counts as expired at its
 * creation plus the maximum lifetime of its roles ({@link #expiresAt(ApiKeyLifetime)}). An admin limits the requests
 * of a key per minute ({@link #getRateLimit()}); {@link #UNLIMITED} by default. The DCIS records when the key was
 * created and when it was last used; it updates the time of the last use at most once per
 * {@link #LAST_USED_RESOLUTION}, so that a series of requests writes to the database once.</p>
 *
 * <p>Immutable; state changes return modified copies. Revoking deletes the key.</p>
 *
 * @author klenkes74
 * @since 2.1.1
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
    private final Integer version;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;

    /** The user profile whose permissions the key carries. */
    private final UUID ownerProfileId;
    /** The prefix {@code dcis_<id>} of the key: no secret. */
    private final String prefix;
    /** The digest of the whole key, 64 lowercase hexadecimal digits ({@link ApiKeyDigest}). */
    private final String secretHash;
    /** The id of the server key of the digest; {@code null} for a plain SHA-256 hash of the first version. */
    private final String digestKeyId;
    /** What the owner uses the key for. */
    private final String description;
    /** The roles of the key; a request uses only those that the owner still holds. */
    private final Set<UserRole> roles;
    /** The key is valid until this time; {@code null} only for a key of the first version. */
    private final OffsetDateTime expires;
    /** The time of the last use, at the resolution of {@link #LAST_USED_RESOLUTION}; {@code null} if never used. */
    private final OffsetDateTime lastUsed;
    /** The most requests per minute; {@link #UNLIMITED} (or any value below one) for no limit. */
    private final int rateLimit;

    /**
     * Creates a key of a user profile without a rate limit.
     *
     * @param ownerProfileId the user profile whose permissions the key carries.
     * @param secret         the new key in plain text; the key keeps only its prefix and its digest.
     * @param digest         the digest of the stored key.
     * @param description    what the owner uses the key for; stripped.
     * @param roles          the roles of the key; {@code null} for none.
     * @param expires        the end of the validity.
     * @param clock          the clock to read the creation time from.
     * @return a new, not yet persisted key with a fresh id.
     */
    public static ApiKey issue(
            final UUID ownerProfileId, final ApiKeySecret secret, final ApiKeyDigest digest, final String description,
            final Set<UserRole> roles, final OffsetDateTime expires, final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        ApiKeyDigest.Digest computed = digest.digest(secret);
        return ApiKey.builder()
                .id(UUID.randomUUID())
                .ownerProfileId(ownerProfileId)
                .prefix(secret.prefix())
                .secretHash(computed.value())
                .digestKeyId(computed.keyId())
                .description(strip(description))
                .roles(copyOf(roles))
                .expires(expires)
                .rateLimit(UNLIMITED)
                .created(now)
                .modified(now)
                .build();
    }

    /**
     * @return the roles of the key; never {@code null}, maybe empty.
     */
    public Set<UserRole> getRoles() {
        return Collections.unmodifiableSet(copyOf(roles));
    }

    /**
     * @param ownerRoles the current, verified roles of the owner.
     * @return the roles of a request with the key: the roles of the key that the owner still holds.
     */
    public Set<UserRole> effectiveRoles(final Set<UserRole> ownerRoles) {
        Set<UserRole> result = copyOf(roles);
        result.retainAll(ownerRoles == null ? Set.of() : ownerRoles);
        return Collections.unmodifiableSet(result);
    }

    /**
     * @param lifetime the maximum lifetimes.
     * @return the end of the validity: the stored expiry, or for a key without one its creation plus the maximum
     *         lifetime of its roles.
     */
    public OffsetDateTime expiresAt(final ApiKeyLifetime lifetime) {
        return expires != null ? expires : lifetime.latestExpiry(roles, created);
    }

    /**
     * @param now      the current time.
     * @param lifetime the maximum lifetimes, for a key without a stored expiry.
     * @return {@code true} if the time has reached the end of the validity ({@link #expiresAt(ApiKeyLifetime)}).
     */
    public boolean isExpired(final OffsetDateTime now, final ApiKeyLifetime lifetime) {
        return !now.isBefore(expiresAt(lifetime));
    }

    /**
     * @return {@code true} if the key has a rate limit: at least one request per minute.
     */
    public boolean isRateLimited() {
        return rateLimit > 0;
    }

    /**
     * @param presented the key that a client sent.
     * @param digest    the digest of the stored key.
     * @return {@code true} if the presented key is this key; the digests are compared in constant time.
     */
    public boolean matches(final ApiKeySecret presented, final ApiKeyDigest digest) {
        return presented.prefix().equals(prefix) && digest.matches(presented, digestKeyId, secretHash);
    }

    /**
     * Changes what the owner chooses: description, roles, and expiry.
     *
     * @param newDescription what the owner uses the key for; stripped.
     * @param newRoles       the roles of the key; {@code null} for none.
     * @param newExpires     the end of the validity.
     * @param clock          the clock to read the time of the change from.
     * @return the changed copy of this key.
     */
    public ApiKey withDetails(
            final String newDescription, final Set<UserRole> newRoles, final OffsetDateTime newExpires,
            final Clock clock) {
        return toBuilder().description(strip(newDescription)).roles(copyOf(newRoles)).expires(newExpires)
                .modified(OffsetDateTime.now(clock)).build();
    }

    /**
     * @param newRateLimit the most requests per minute; {@link #UNLIMITED} for no limit.
     * @param clock        the clock to read the time of the change from.
     * @return the copy of this key with the rate limit.
     */
    public ApiKey withRateLimit(final int newRateLimit, final Clock clock) {
        return toBuilder().rateLimit(newRateLimit).modified(OffsetDateTime.now(clock)).build();
    }

    /**
     * @param now the time of a use.
     * @return {@code true} if the use changes the stored time of the last use: the key was never used, or its last
     *         use is at least {@link #LAST_USED_RESOLUTION} ago.
     */
    public boolean needsUsageUpdate(final OffsetDateTime now) {
        return lastUsed == null || !lastUsed.plus(LAST_USED_RESOLUTION).isAfter(now);
    }

    /**
     * @param now the time of the use.
     * @return the copy of this key with the time of the last use.
     */
    public ApiKey usedAt(final OffsetDateTime now) {
        return toBuilder().lastUsed(now).build();
    }

    private static String strip(final String text) {
        return text == null ? null : text.strip();
    }

    private static Set<UserRole> copyOf(final Set<UserRole> source) {
        Set<UserRole> result = EnumSet.noneOf(UserRole.class);
        if (source != null) {
            result.addAll(source);
        }
        return result;
    }
}
