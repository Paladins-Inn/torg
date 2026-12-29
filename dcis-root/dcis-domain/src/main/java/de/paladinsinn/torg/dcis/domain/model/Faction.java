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
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Faction -- the tenant of the DCIS (ADR-043), for example the Delphi Council.
 *
 * <p>Immutable; state changes return modified copies. The slug ({@link FactionSlug}) is set at creation and never
 * changes, so the operatives keep their reference to the faction. A deleted faction keeps its slug, and no other
 * faction reuses it.</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "slug", "name", "cosm", "deleted"})
public class Faction {
    /** The slug of the default cosm. */
    public static final String DEFAULT_COSM = "core-earth";
    /** The ID of the default cosm in the Torg Codex. */
    public static final UUID DEFAULT_COSM_ID = UUID.fromString("f56ffdc1-8637-4ebb-835f-4a39e24f21da");

    private final UUID id;
    /**
     * The version of the stored faction for optimistic locking; {@code null} for a new faction. It never leaves the
     * DCIS: neither the REST API nor the UI shows it, the form only carries it back hidden (to-do 37).
     */
    private final Integer version;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    /** Set when the faction has been deleted. */
    private final OffsetDateTime deleted;

    /** The slug of the faction; set at creation and never changed. */
    private final String slug;
    /** The name of the faction. */
    private final String name;
    /** The public description of the faction. */
    private final String description;
    /** The slug of the cosm of the faction, as used in the Torg Codex; set at creation and never changed. */
    private final String cosm;
    /** The ID of the cosm in the Torg Codex; set at creation together with the cosm and never changed. */
    private final UUID cosmId;
    /** The name of the system shown in the UI while the faction is selected; {@code null} for the default. */
    private final String systemName;

    // The images of the faction (ADR-042, ADR-043): copies in the shared image function; null for none.
    /** The logo; without one the brand shows the cosm logo. */
    private final FactionImage logo;
    /** The favicon, a square PNG image; without one the browser tab shows the cosm logo. */
    private final FactionImage favicon;
    /** The large symbol image, shown in articles through {@code ![Alt](faction:symbol)}. */
    private final FactionImage symbol;

    /** The revision of the last event of the Torg Codex, which leads the factions; {@code null} if there was none. */
    private final Long codexRevision;
    /**
     * Set when the Torg Codex deleted the faction while it still had active operatives (ADR-043): the faction stays
     * readable, and nobody can choose it any more.
     */
    private final OffsetDateTime withdrawn;
    /** Where the cosm comes from; decides whether the DCIS hides it together with the Torg Codex. */
    @Builder.Default
    private final FactionFieldSource cosmSource = FactionFieldSource.DCIS;
    /** Where the system name comes from. */
    @Builder.Default
    private final FactionFieldSource systemNameSource = FactionFieldSource.DCIS;
    /** Where the description comes from. */
    @Builder.Default
    private final FactionFieldSource descriptionSource = FactionFieldSource.DCIS;

    /**
     * Creates a new, not yet persisted faction.
     *
     * @param slug        the slug of the faction.
     * @param name        the name of the faction.
     * @param description the description of the faction, may be {@code null}.
     * @param cosm        the slug of the cosm of the faction.
     * @param cosmId      the ID of the cosm in the Torg Codex.
     * @param systemName  the system name shown in the UI, may be {@code null} or blank for the default.
     * @param clock       the clock to read the creation time from.
     * @return a new faction with a fresh id.
     */
    public static Faction newFor(final String slug, final String name, final String description, final String cosm,
                                 final UUID cosmId, final String systemName, final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return Faction.builder()
                .id(UUID.randomUUID())
                .slug(slug)
                .name(name)
                .description(description)
                .cosm(cosm)
                .cosmId(cosmId)
                .systemName(blankToNull(systemName))
                .created(now)
                .modified(now)
                .build();
    }

    /**
     * Changes name, description, and system name; slug and cosm stay.
     *
     * @param name        the new name.
     * @param description the new description, may be {@code null}.
     * @param systemName  the new system name, may be {@code null} or blank for the default.
     * @param clock       the clock to read the time of the change from.
     * @return the changed copy of this faction.
     */
    public Faction withDetails(final String name, final String description, final String systemName,
                               final Clock clock) {
        return toBuilder()
                .name(name)
                .description(description)
                .systemName(blankToNull(systemName))
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * The one place that decides which system name the UI shows.
     *
     * @param defaultName the name of the system that applies when the faction sets none.
     * @return the system name of the faction, or the default if the faction sets none.
     */
    public String displaySystemName(final String defaultName) {
        return systemName == null || systemName.isBlank() ? defaultName : systemName;
    }

    /**
     * @param kind the kind of the image.
     * @return the image of this kind; {@code null} if the faction has none.
     */
    public FactionImage image(final FactionImageKind kind) {
        return switch (kind) {
            case LOGO -> logo;
            case FAVICON -> favicon;
            case SYMBOL -> symbol;
        };
    }

    /**
     * Sets or removes one image; the other fields stay.
     *
     * @param kind  the kind of the image.
     * @param image the new image; {@code null} removes the image.
     * @param clock the clock to read the time of the change from.
     * @return the changed copy of this faction.
     */
    public Faction withImage(final FactionImageKind kind, final FactionImage image, final Clock clock) {
        FactionBuilder builder = toBuilder().modified(OffsetDateTime.now(clock));
        if (kind == FactionImageKind.LOGO) {
            builder.logo(image);
        } else if (kind == FactionImageKind.FAVICON) {
            builder.favicon(image);
        } else {
            builder.symbol(image);
        }
        return builder.build();
    }

    /**
     * Takes over the state of the Torg Codex. The Torg Codex hides the cosm, the system name, and the description of a
     * restricted faction, and a description that it censors in part. A hidden field loses the value that came from the Torg
     * Codex and keeps a value of the DCIS ({@link FactionFieldSource}). The deletion is no part of it.
     *
     * @param source  the state of the Torg Codex.
     * @param cosm    the cosm of the event; {@code null} to keep the stored one.
     * @param unknown the cosm that stands for a hidden one.
     * @return the changed copy; equal in every field if the event changes nothing.
     */
    public Faction withCodexState(final CodexFaction source, final Cosm cosm, final Cosm unknown) {
        FactionBuilder builder = toBuilder()
                .name(source.name())
                .codexRevision(source.revision());
        if (source.description() != null) {
            builder.description(source.description()).descriptionSource(FactionFieldSource.CODEX);
        } else if (descriptionSource != FactionFieldSource.DCIS) {
            builder.description(null).descriptionSource(FactionFieldSource.WITHHELD);
        }
        if (!source.restricted()) {
            builder.systemName(blankToNull(source.systemName())).systemNameSource(FactionFieldSource.CODEX);
        } else if (systemNameSource != FactionFieldSource.DCIS) {
            builder.systemName(null).systemNameSource(FactionFieldSource.WITHHELD);
        }
        if (cosm != null) {
            builder.cosm(cosm.slug()).cosmId(cosm.id()).cosmSource(FactionFieldSource.CODEX);
        } else if (source.restricted() && cosmSource != FactionFieldSource.DCIS) {
            builder.cosm(unknown.slug()).cosmId(unknown.id()).cosmSource(FactionFieldSource.WITHHELD);
        }
        return builder.build();
    }

    /**
     * @return the names of the fields whose former values the Torg Codex hides now; the history must not show them.
     */
    public Set<String> withheldFields() {
        return Stream.of(withheld("cosm", cosmSource), withheld("systemName", systemNameSource),
                withheld("description", descriptionSource)).flatMap(Optional::stream).collect(Collectors.toUnmodifiableSet());
    }

    private static Optional<String> withheld(final String field, final FactionFieldSource source) {
        return source == FactionFieldSource.WITHHELD ? Optional.of(field) : Optional.empty();
    }

    /**
     * Marks the faction as deleted by the Torg Codex although it still has active operatives.
     *
     * @param clock the clock to read the time from.
     * @return the withdrawn copy; a faction that is withdrawn already keeps its time.
     */
    public Faction withdraw(final Clock clock) {
        return withdrawn != null ? this : toBuilder().withdrawn(OffsetDateTime.now(clock)).build();
    }

    /**
     * @return the copy that is neither deleted nor withdrawn.
     */
    public Faction reinstate() {
        return toBuilder().deleted(null).withdrawn(null).build();
    }

    /**
     * @return {@code true} if nobody can choose the faction any more, although it is not deleted.
     */
    public boolean isWithdrawn() {
        return withdrawn != null;
    }

    private static String blankToNull(final String value) {
        return value == null || value.isBlank() ? null : value;
    }

    /**
     * @return {@code true} if the faction has been deleted.
     */
    public boolean isDeleted() {
        return deleted != null;
    }

    /**
     * Deletes the faction (soft delete); the slug stays taken.
     *
     * @param clock the clock to read the time of the deletion from.
     * @return the deleted copy of this faction.
     */
    public Faction delete(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder()
                .deleted(now)
                .modified(now)
                .build();
    }
}
