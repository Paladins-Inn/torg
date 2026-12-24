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
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * The user profile: the account of a user in the DCIS (ADR-056, data protection concept). A user with the role
 * {@code HANDLER}, {@code COMMANDER}, {@code JUDGE}, {@code ORGA}, or {@code ADMIN} is a user profile with this role;
 * there are no entities of their own for these roles.
 *
 * <p>The pair of {@code issuer} and {@code subject} of the OpenID Connect login identifies the profile; the DCIS
 * creates the profile at the first login of the user. The {@code userName} is the {@code preferred_username} of the
 * login: the unique name of the user in the DCIS. The roles mirror the roles
 * that the identity provider gives the user. No role is fixed: the owner adds and removes {@code HANDLER} and
 * {@code COMMANDER} (ADR-056).</p>
 *
 * <p>Immutable; state changes return modified copies. Deleting deactivates the profile (soft delete); restoring
 * activates it again.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "roles", "deleted"})
public class UserProfile {
    private final UUID id;
    /** The version of the stored profile for optimistic locking; {@code null} for a new profile. */
    private final Integer version;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    /** Set when the profile has been deactivated. */
    private final OffsetDateTime deleted;

    /** The OpenID Connect issuer of the user; private, only {@code ADMIN} sees it. */
    private final String issuer;
    /** The OpenID Connect subject of the user, the user id at the identity provider; only {@code ADMIN} sees it. */
    private final String subject;
    /** The {@code preferred_username} of the login: the unique name of the user. */
    private final String userName;
    /** The name of the profile that other users see. */
    private final String name;
    /** The email address; only the owner and {@code ADMIN} see it. */
    private final String email;
    /** The Discord ID; only the owner and {@code ADMIN} see it. */
    private final String discordId;
    /** Whether anonymous users and other users may see the profile. */
    private final boolean publiclyVisible;
    /** The roles; may be empty. */
    private final Set<UserRole> roles;
    /** The ids of the profiles that the user does not want to share a gaming session with. */
    private final Set<UUID> blacklist;
    /**
     * The slugs of the factions (tenants, ADR-043) for which a commander wants to run missions and notes to
     * operatives; empty by default.
     */
    private final Set<String> commanderFactions;
    /**
     * When the DCIS last checked the roles and the account at the identity provider for a request with an API key
     * (ADR-061); {@code null} if it never did. An API key works with the stored roles only while this check is recent.
     */
    private final OffsetDateTime rolesVerified;
    /**
     * The IANA id of the time zone in which the web UI shows times to the user, for example {@code Europe/Berlin}
     * (ADR-044); {@value TimeZoneIds#UTC} if not set. A new profile takes the zone of the browser of the first login
     * if it is known; profiles created before the time zones existed have UTC.
     */
    private final String timeZone;

    /**
     * Creates the profile of a user at their first login.
     *
     * @param issuer   the OpenID Connect issuer.
     * @param subject  the OpenID Connect subject.
     * @param userName the {@code preferred_username} of the login.
     * @param name     the name of the profile; the user name if {@code null} or blank.
     * @param email    the email address of the login, may be {@code null}.
     * @param roles    the roles of the new profile, exactly as given; {@code null} for none.
     * @param clock    the clock to read the creation time from.
     * @return a new, not yet persisted profile with a fresh id; not publicly visible; time zone UTC.
     */
    public static UserProfile newFor(
            final String issuer,
            final String subject,
            final String userName,
            final String name,
            final String email,
            final Set<UserRole> roles,
            final Clock clock) {
        return newFor(issuer, subject, userName, name, email, roles, null, clock);
    }

    /**
     * Creates the profile of a user at their first login, in the time zone of the browser of the login.
     *
     * @param issuer   the OpenID Connect issuer.
     * @param subject  the OpenID Connect subject.
     * @param userName the {@code preferred_username} of the login.
     * @param name     the name of the profile; the user name if {@code null} or blank.
     * @param email    the email address of the login, may be {@code null}.
     * @param roles    the roles of the new profile, exactly as given; {@code null} for none.
     * @param timeZone the IANA time zone id of the browser; {@code null}, blank, or unknown for UTC.
     * @param clock    the clock to read the creation time from.
     * @return a new, not yet persisted profile with a fresh id; not publicly visible.
     */
    @SuppressWarnings("java:S107") // the data of a login; a parameter object would only repeat them
    public static UserProfile newFor(
            final String issuer,
            final String subject,
            final String userName,
            final String name,
            final String email,
            final Set<UserRole> roles,
            final String timeZone,
            final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return UserProfile.builder()
                .id(UUID.randomUUID())
                .issuer(issuer)
                .subject(subject)
                .userName(userName)
                .name(name == null || name.isBlank() ? userName : name.strip())
                .email(email == null || email.isBlank() ? null : email.strip())
                .publiclyVisible(false)
                .roles(copyOf(roles))
                .blacklist(Set.of())
                .commanderFactions(Set.of())
                .timeZone(TimeZoneIds.orUtc(timeZone))
                .created(now)
                .modified(now)
                .build();
    }

    /**
     * @return the roles; never {@code null}, maybe empty.
     */
    public Set<UserRole> getRoles() {
        return Collections.unmodifiableSet(copyOf(roles));
    }

    /**
     * @return the ids of the blocked profiles; never {@code null}.
     */
    public Set<UUID> getBlacklist() {
        return blacklist == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(blacklist));
    }

    /**
     * @return the slugs of the factions for which the commander runs missions and notes to operatives, sorted; never
     *         {@code null}.
     */
    public Set<String> getCommanderFactions() {
        return commanderFactions == null ? Set.of() : Collections.unmodifiableSet(new TreeSet<>(commanderFactions));
    }

    /**
     * @return the IANA id of the time zone of the user; {@value TimeZoneIds#UTC} if none is set.
     */
    public String getTimeZone() {
        return timeZone == null ? TimeZoneIds.UTC : timeZone;
    }

    /**
     * @param role the role.
     * @return {@code true} if the profile has the role.
     */
    public boolean hasRole(final UserRole role) {
        return getRoles().contains(role);
    }

    /**
     * Changes the data that the owner, a judge, or an admin edits; identity, email, and roles stay.
     *
     * @param name            the new name.
     * @param publiclyVisible whether the profile is public.
     * @param blacklist       the ids of the blocked profiles.
     * @param clock           the clock to read the time of the change from.
     * @return the changed copy of this profile.
     */
    public UserProfile withDetails(
            final String name, final boolean publiclyVisible, final Set<UUID> blacklist, final Clock clock) {
        return withDetails(name, publiclyVisible, blacklist, null, clock);
    }

    /**
     * Changes the data that the owner, a judge, or an admin edits, the time zone included; identity, email, and roles
     * stay.
     *
     * @param name            the new name.
     * @param publiclyVisible whether the profile is public.
     * @param blacklist       the ids of the blocked profiles.
     * @param newTimeZone     the IANA id of the new time zone, stripped; {@code null} keeps the stored zone.
     * @param clock           the clock to read the time of the change from.
     * @return the changed copy of this profile.
     */
    public UserProfile withDetails(final String name, final boolean publiclyVisible, final Set<UUID> blacklist,
                                   final String newTimeZone, final Clock clock) {
        return toBuilder()
                .name(name == null ? null : name.strip())
                .publiclyVisible(publiclyVisible)
                .blacklist(blacklist == null ? Set.of() : Set.copyOf(blacklist))
                .timeZone(newTimeZone == null ? timeZone : newTimeZone.strip())
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * Changes the factions for which a commander runs missions and notes to operatives; roles and all other data stay.
     *
     * @param factionSlugs the slugs of the factions.
     * @param clock        the clock to read the time of the change from.
     * @return the changed copy of this profile.
     */
    public UserProfile withCommanderFactions(final Set<String> factionSlugs, final Clock clock) {
        return toBuilder()
                .commanderFactions(factionSlugs == null ? Set.of() : Set.copyOf(factionSlugs))
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * Changes the roles to exactly the given ones.
     *
     * @param newRoles the new roles.
     * @param clock    the clock to read the time of the change from.
     * @return the changed copy of this profile.
     */
    public UserProfile withRoles(final Set<UserRole> newRoles, final Clock clock) {
        // New roles from a token or a manager are not verified at the identity provider: the next API key request
        // checks them again (ADR-061), so a role that a stale token brings back cannot live on through an API key.
        return toBuilder()
                .roles(copyOf(newRoles))
                .modified(OffsetDateTime.now(clock))
                .rolesVerified(null)
                .build();
    }

    /**
     * Takes the user name of a new login; the identity provider may have renamed the user.
     *
     * @param newUserName the {@code preferred_username} of the login.
     * @param clock       the clock to read the time of the change from.
     * @return the changed copy of this profile.
     */
    public UserProfile withUserName(final String newUserName, final Clock clock) {
        return toBuilder()
                .userName(newUserName)
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @return {@code true} if the profile has been deactivated.
     */
    public boolean isDeleted() {
        return deleted != null;
    }

    /**
     * Deactivates the profile (soft delete); its data, roles, and blacklist stay.
     *
     * @param clock the clock to read the time of the deletion from.
     * @return the deactivated copy of this profile.
     */
    public UserProfile delete(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder().deleted(now).modified(now).build();
    }

    /**
     * Activates the deactivated profile again; its data, roles, and blacklist stay.
     *
     * @param clock the clock to read the time of the change from.
     * @return the active copy of this profile.
     */
    public UserProfile restore(final Clock clock) {
        return toBuilder().deleted(null).modified(OffsetDateTime.now(clock)).build();
    }

    private static Set<UserRole> copyOf(final Set<UserRole> roles) {
        Set<UserRole> result = EnumSet.noneOf(UserRole.class);
        if (roles != null) {
            roles.stream().filter(java.util.Objects::nonNull).forEach(result::add);
        }
        return result;
    }
}
