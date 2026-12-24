/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Operative -- the Storm Knights (PCs) of the Torganized Play.
 *
 * <p>Immutable; state changes return modified copies. The briefings and reports of an operative are read in queries of
 * their own and are not part of this object, like its history (ADR-053).</p>
 *
 * @author klenkes74
 * @since 1.0.0
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "faction", "owner", "name", "cosm", "xp", "money", "deleted"})
public class Operative {
    /** Slug of Core Earth; the default cosm of new operatives. */
    public static final String CORE_EARTH = "core-earth";
    /** Slug of the Delphi Council; the default faction (tenant) of operatives. */
    public static final String DEFAULT_FACTION = "delphi-council";
    /** The name prefix of pseudonymized operatives. */
    public static final String PSEUDONYM_PREFIX = "pseudonym-";

    private final UUID id;
    /**
     * The version of the stored operative for optimistic locking; {@code null} for a new operative. It never leaves the
     * DCIS: neither the REST API nor the UI shows it, the forms only carry it back hidden (to-do 37).
     */
    private final Integer version;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    /** Set when the operative has been retired. */
    private final OffsetDateTime deleted;

    /** The faction (tenant) slug this operative belongs to; set at creation and never changed. */
    @Builder.Default
    private final String faction = DEFAULT_FACTION;
    /**
     * The id of the user profile of the handler (player) who owns the operative; {@code null} if the operative belongs
     * to the organisation, for example after its pseudonymization (ADR-041).
     */
    private final UUID owner;
    /**
     * The name of the user profile that owns the operative, for display only; filled when the operative is read and
     * never stored with the operative. {@code null} if nobody owns the operative or the name is unknown.
     */
    private final String ownerName;
    /** The name of the operative. Needs to be unique among the operatives of its owner. */
    private final String name;

    /** The slug of the cosm this operative is from. */
    @Builder.Default
    private final String cosm = CORE_EARTH;
    /** The occupation (free text). */
    private final String occupation;
    /** The portrait: an uploaded image ({@code /images/<uuid>}) or an external {@code https://} url. */
    private final String portraitUrl;
    /** The XP this operative has accumulated. */
    private final long xp;
    /** The money this operative has accumulated. */
    private final long money;

    /** Public description of this operative (accessible to everyone). */
    private final String description;
    /** Delphi Council internal notes relating to the operative. */
    private final String notes;

    /**
     * Creates a new, not yet persisted operative of the given owner.
     *
     * @param owner the id of the user profile that owns the operative.
     * @param clock the clock to read the creation time from.
     * @return a new operative with a fresh id.
     */
    public static Operative newFor(final UUID owner, final Clock clock) {
        return newFor(DEFAULT_FACTION, owner, clock);
    }

    /**
     * Creates a new, not yet persisted operative of the given faction and owner.
     *
     * @param faction the faction (tenant) slug.
     * @param owner   the id of the user profile that owns the operative.
     * @param clock   the clock to read the creation time from.
     * @return a new operative with a fresh id.
     */
    public static Operative newFor(final String faction, final UUID owner, final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return Operative.builder()
                .id(UUID.randomUUID())
                .faction(faction)
                .owner(owner)
                .created(now)
                .modified(now)
                .build();
    }

    /**
     * @return the Delphi Council security clearance derived from the XP.
     */
    public ClearanceLevel getClearance() {
        return OperativeClearance.forXp(xp);
    }

    /**
     * @return {@code true} if the operative has been retired.
     */
    public boolean isRetired() {
        return deleted != null;
    }

    /**
     * Retires the operative.
     *
     * @param clock the clock to read the retirement time from.
     * @return a retired copy of this operative.
     */
    public Operative retire(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder()
                .deleted(now)
                .modified(now)
                .build();
    }

    /**
     * Reactivates a retired operative: the retirement time is removed, so the operative can be registered for
     * briefings and reports again. Everything else stays as it is; a pseudonymized operative keeps its pseudonym and
     * stays without owner, and the removed data is not restored.
     *
     * @param clock the clock to read the time of the change from.
     * @return an active copy of this operative.
     */
    public Operative reactivate(final Clock clock) {
        return toBuilder()
                .deleted(null)
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @return {@code true} if the operative has been pseudonymized (ADR-041): nobody owns it, and its name is the
     *         pseudonym that {@link #pseudonymize(Clock)} gives it.
     */
    public boolean isPseudonymized() {
        return owner == null && id != null && pseudonymOf(id).equals(name);
    }

    /**
     * A pseudonymized operative that is still retired is frozen (ADR-041): nothing of it may change until it is
     * reactivated. Because its name can not change in this state, the check by the name stays reliable.
     *
     * @return {@code true} if the operative is pseudonymized and retired.
     */
    public boolean isFrozen() {
        return isRetired() && isPseudonymized();
    }

    private static String pseudonymOf(final UUID id) {
        return PSEUDONYM_PREFIX + id.toString().replace("-", "");
    }

    /**
     * @param profile the id of a user profile; {@code null} for a caller without a profile.
     * @return {@code true} if the user profile owns the operative. Nobody owns an operative of the organisation.
     */
    public boolean isOwnedBy(final UUID profile) {
        return owner != null && owner.equals(profile);
    }

    /**
     * @return {@code true} if the operative may get a new owner: it is active and nobody owns it, for example a
     *         pseudonymized operative after its reactivation (ADR-041).
     */
    public boolean isAssignable() {
        return owner == null && !isRetired();
    }

    /**
     * Gives the operative a new owner (ADR-041). Everything else stays as it is; a pseudonymized operative keeps its
     * pseudonym until the new owner renames it. The caller checks that the operative is {@link #isAssignable()}.
     *
     * @param newOwner the id of the user profile of the new owner.
     * @param clock    the clock to read the time of the change from.
     * @return the copy of this operative with the new owner.
     */
    public Operative assignOwner(final UUID newOwner, final Clock clock) {
        return toBuilder()
                .owner(newOwner)
                .ownerName(null)
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * Pseudonymizes (and retires) the operative: the owner is removed, so the operative belongs to the organisation,
     * the name is replaced, description and portrait are dropped (ADR-041). Faction, cosm, occupation, XP, money, and
     * notes are kept, and so are its registrations for briefings and reports, which refer to the operative by its id.
     *
     * @param clock the clock to read the time from.
     * @return the pseudonymized copy of this operative.
     */
    public Operative pseudonymize(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder()
                .owner(null)
                .ownerName(null)
                .name(pseudonymOf(id))
                .description(null)
                .portraitUrl(null)
                .deleted(deleted == null ? now : deleted)
                .modified(now)
                .build();
    }
}
