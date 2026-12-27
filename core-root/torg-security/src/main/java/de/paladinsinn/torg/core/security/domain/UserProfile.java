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
import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

/**
 * The user profile of a Torg system (ADR-064): the account of a user who signed in with OpenID Connect. The pair of
 * {@code issuer} and {@code subject} identifies the profile; the system creates it at the first login. The
 * {@code userName} is the unique {@code preferred_username} of the login. The roles mirror the role groups of the user
 * at the identity provider (ADR-056) and are stored as strings of the role catalogue ({@link RoleCatalogue}).
 *
 * <p>The profile carries the core fields of every system: the encrypted contact data and credentials (email, Discord
 * id, DriveThruRPG API key; the persistence encrypts them, ADR-009), the digest of the Discord id for the unique lookup,
 * the preferred notification channel (ADR-055), the time zone, the soft lock of an admin, the account lifecycle of the
 * Torg Codex (closed, purged after the retention unless on hold), and the typed attributes of the profile extensions.
 * {@link #toString()} shows no personal data.</p>
 *
 * <p>Immutable; state changes return modified copies.</p>
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "version", "roles", "locked", "closedAt", "retentionHold"})
public class UserProfile {
    private final UUID id;
    /** The version of the stored profile for optimistic locking; {@code null} for a new profile. */
    private final Long version;
    private final Instant created;
    private final Instant modified;

    /** The OpenID Connect issuer of the user. */
    private final String issuer;
    /** The OpenID Connect subject of the user, the user id at the identity provider. */
    private final String subject;
    /** The {@code preferred_username} of the login: the unique name of the user. */
    private final String userName;
    /** The name that other users see. */
    private final String name;
    /** The email address; stored encrypted. */
    private final String email;
    /** The Discord user id; stored encrypted. */
    private final String discordId;
    /** The keyed digest of the Discord user id, for the unique lookup; {@code null} without Discord id. */
    private final String discordIdDigest;
    /** The DriveThruRPG API key of the user; stored encrypted; {@code null} if none. */
    private final String driveThruRpgApiKey;
    /**
     * The channel by which the user prefers to get notifications (ADR-055); {@code null} for the default order: Discord
     * if linked, otherwise email.
     */
    private final NotificationChannelPreference preferredNotificationChannel;
    /** The IANA id of the time zone of the web UI (ADR-044). */
    private final String timeZone;
    /** Whether other users may see the profile. */
    private final boolean publiclyVisible;
    /** The roles of the role catalogue. */
    private final Set<String> roles;
    /** When the roles were last checked at the identity provider for an API key (ADR-061); {@code null} if never. */
    private final Instant rolesVerified;
    /** Set while an admin has locked the profile (soft lock); {@code null} for an active profile. */
    private final Instant locked;
    /** Set when the account was closed. */
    private final Instant closedAt;
    /** The time after which the closed account is purged. */
    private final Instant purgeAfter;
    /** Keeps a closed account beyond its purge time. */
    private final boolean retentionHold;
    /** The values of the profile extensions by attribute name. */
    private final Map<String, String> attributes;

    /**
     * Creates the profile of a user at the first login.
     *
     * @param id       the id of the new profile.
     * @param identity the issuer and subject of the login.
     * @param userName the {@code preferred_username} of the login.
     * @param name     the name; the user name if {@code null} or blank.
     * @param email    the email address of the login; {@code null} or blank for none.
     * @param roles    the roles of the login; {@code null} for none.
     * @param timeZone the time zone of the browser; {@code null}, blank, or unknown for UTC.
     * @param clock    the clock.
     * @return a new, not yet persisted profile; not publicly visible.
     */
    @SuppressWarnings("java:S107") // the data of a login; a parameter object would only repeat them
    public static UserProfile newFor(final UUID id, final Identity identity, final String userName,
                                     final String name, final String email, final Collection<String> roles,
                                     final String timeZone, final Clock clock) {
        Instant now = clock.instant();
        return UserProfile.builder()
                .id(id)
                .issuer(identity.issuer())
                .subject(identity.subject())
                .userName(userName)
                .name(name == null || name.isBlank() ? userName : name.strip())
                .email(email == null || email.isBlank() ? null : email.strip())
                .timeZone(TimeZoneIds.orUtc(timeZone))
                .roles(sorted(roles))
                .attributes(Map.of())
                .created(now)
                .modified(now)
                .build();
    }

    /**
     * The OpenID Connect identity of a user.
     *
     * @param issuer  the issuer.
     * @param subject the subject.
     */
    public record Identity(String issuer, String subject) {
        /**
         * Validates the identity.
         *
         * @param issuer  the issuer.
         * @param subject the subject.
         */
        public Identity {
            Objects.requireNonNull(issuer, "issuer");
            Objects.requireNonNull(subject, "subject");
        }
    }

    /**
     * @return the identity of the profile.
     */
    public Identity identity() {
        return new Identity(issuer, subject);
    }

    /**
     * @return the roles, sorted; never {@code null}.
     */
    public Set<String> getRoles() {
        return Collections.unmodifiableSet(sorted(roles));
    }

    /**
     * @return the attributes, sorted by name; never {@code null}.
     */
    public Map<String, String> getAttributes() {
        return Collections.unmodifiableMap(attributes == null ? new TreeMap<>() : new TreeMap<>(attributes));
    }

    /**
     * @return the time zone; {@value TimeZoneIds#UTC} if none is set.
     */
    public String getTimeZone() {
        return timeZone == null ? TimeZoneIds.UTC : timeZone;
    }

    /**
     * @param role a role.
     * @return {@code true} if the profile holds the role.
     */
    public boolean hasRole(final String role) {
        return getRoles().contains(role);
    }

    /**
     * @return {@code true} if an admin has locked the profile.
     */
    public boolean isLocked() {
        return locked != null;
    }

    /**
     * @return {@code true} if the account is closed.
     */
    public boolean isClosed() {
        return closedAt != null;
    }

    /**
     * @return {@code true} if the profile is neither locked nor closed: it signs in, and its API keys work.
     */
    public boolean isActive() {
        return !isLocked() && !isClosed();
    }

    /**
     * @return {@code true} if the profile has a DriveThruRPG API key.
     */
    public boolean hasDriveThruRpgApiKey() {
        return driveThruRpgApiKey != null;
    }

    /**
     * @param now the current time.
     * @return {@code true} if the account is closed, not on hold, and its purge time has come.
     */
    public boolean isPurgeDue(final Instant now) {
        return isClosed() && !retentionHold && purgeAfter != null && !purgeAfter.isAfter(now);
    }

    /**
     * Changes the data that the owner or an admin edits; identity, contact data, credentials, and roles stay.
     *
     * @param newName            the new name, stripped.
     * @param newPubliclyVisible whether the profile is public.
     * @param newTimeZone        the new time zone, stripped; {@code null} keeps the stored zone.
     * @param newAttributes      the new attributes; {@code null} keeps the stored attributes.
     * @param clock              the clock.
     * @return the changed copy.
     */
    public UserProfile withDetails(final String newName, final boolean newPubliclyVisible, final String newTimeZone,
                                   final Map<String, String> newAttributes, final Clock clock) {
        return toBuilder()
                .name(newName == null ? null : newName.strip())
                .publiclyVisible(newPubliclyVisible)
                .timeZone(newTimeZone == null ? timeZone : newTimeZone.strip())
                .attributes(newAttributes == null ? attributes : new TreeMap<>(newAttributes))
                .modified(clock.instant())
                .build();
    }

    /**
     * @return the notification channels in the order of delivery: the preferred channel first, the other one as
     *         fallback; Discord first without a preference (ADR-055).
     */
    public List<NotificationChannelPreference> notificationChannelOrder() {
        return NotificationChannelPreference.deliveryOrder(preferredNotificationChannel);
    }

    /**
     * @param preference the preferred notification channel; {@code null} for the default order.
     * @param clock      the clock.
     * @return the changed copy.
     */
    public UserProfile withPreferredNotificationChannel(final NotificationChannelPreference preference,
                                                        final Clock clock) {
        return toBuilder().preferredNotificationChannel(preference).modified(clock.instant()).build();
    }

    /**
     * Changes the roles to exactly the given ones. The new roles are not verified at the identity provider for API
     * keys, so the next request with an API key checks them again (ADR-061).
     *
     * @param newRoles the new roles; {@code null} for none.
     * @param clock    the clock.
     * @return the changed copy.
     */
    public UserProfile withRoles(final Collection<String> newRoles, final Clock clock) {
        return toBuilder().roles(sorted(newRoles)).rolesVerified(null).modified(clock.instant()).build();
    }

    /**
     * @param verified the time of the check of the roles at the identity provider.
     * @return the copy with the time of the check; the time of the last change stays.
     */
    public UserProfile withRolesVerified(final Instant verified) {
        return toBuilder().rolesVerified(verified).build();
    }

    /**
     * @param newUserName the {@code preferred_username} of a new login.
     * @param clock       the clock.
     * @return the renamed copy.
     */
    public UserProfile withUserName(final String newUserName, final Clock clock) {
        return toBuilder().userName(newUserName).modified(clock.instant()).build();
    }

    /**
     * @param key   the DriveThruRPG API key, stripped; {@code null} removes it.
     * @param clock the clock.
     * @return the changed copy.
     */
    public UserProfile withDriveThruRpgApiKey(final String key, final Clock clock) {
        return toBuilder().driveThruRpgApiKey(key == null ? null : key.strip()).modified(clock.instant()).build();
    }

    /**
     * @param newDiscordId the verified Discord user id; {@code null} removes the link.
     * @param digest       the keyed digest of the id; ignored without id.
     * @param clock        the clock.
     * @return the changed copy.
     */
    public UserProfile withDiscordId(final String newDiscordId, final String digest, final Clock clock) {
        return toBuilder().discordId(newDiscordId).discordIdDigest(newDiscordId == null ? null : digest)
                .modified(clock.instant()).build();
    }

    /**
     * @param clock the clock.
     * @return the locked copy; a locked profile keeps its first lock time.
     */
    public UserProfile lock(final Clock clock) {
        Instant now = clock.instant();
        return toBuilder().locked(locked == null ? now : locked).modified(now).build();
    }

    /**
     * @param clock the clock.
     * @return the unlocked copy.
     */
    public UserProfile unlock(final Clock clock) {
        return toBuilder().locked(null).modified(clock.instant()).build();
    }

    /**
     * Closes the account: it keeps its first closing time and purge time.
     *
     * @param retention how long a closed account is kept.
     * @param clock     the clock.
     * @return the closed copy.
     */
    public UserProfile close(final Period retention, final Clock clock) {
        Instant now = clock.instant();
        Instant purge = now.atOffset(ZoneOffset.UTC).plus(retention).toInstant();
        return toBuilder().closedAt(closedAt == null ? now : closedAt)
                .purgeAfter(purgeAfter == null ? purge : purgeAfter).modified(now).build();
    }

    /**
     * @param clock the clock.
     * @return the copy with an open account again; the retention hold stays.
     */
    public UserProfile reopen(final Clock clock) {
        return toBuilder().closedAt(null).purgeAfter(null).modified(clock.instant()).build();
    }

    /**
     * @param held  whether the account is kept beyond its purge time.
     * @param clock the clock.
     * @return the changed copy.
     */
    public UserProfile withRetentionHold(final boolean held, final Clock clock) {
        return toBuilder().retentionHold(held).modified(clock.instant()).build();
    }

    private static Set<String> sorted(final Collection<String> roles) {
        Set<String> result = new TreeSet<>();
        if (roles != null) {
            roles.stream().filter(Objects::nonNull).forEach(result::add);
        }
        return result;
    }
}
