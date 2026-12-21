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
import lombok.Singular;
import lombok.ToString;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Operative -- the Storm Knights (PCs) of the Torganized Play.
 *
 * <p>Immutable; state changes return modified copies.</p>
 *
 * @author klenkes74
 * @since 1.0.0
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "faction", "nameSpace", "name", "cosm", "xp", "money", "deleted"})
public final class Operative {
    /** Slug of Core Earth; the default cosm of new operatives. */
    public static final String CORE_EARTH = "core-earth";
    /** Slug of the Delphi Council; the default faction (tenant) of operatives. */
    public static final String DEFAULT_FACTION = "delphi-council";
    /** The namespace of pseudonymized operatives. */
    public static final String PSEUDONYM_NAMESPACE = "torganized-play";
    /** The name prefix of pseudonymized operatives. */
    public static final String PSEUDONYM_PREFIX = "pseudonym-";

    private final UUID id;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    /** Set when the operative has been retired. */
    private final OffsetDateTime deleted;

    /** The faction (tenant) slug this operative belongs to; set at creation and never changed. */
    @Builder.Default
    private final String faction = DEFAULT_FACTION;
    /** The namespace (owning player) this operative belongs to. */
    private final String nameSpace;
    /** The name of the operative. Needs to be unique within the namespace. */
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

    /** The personnel file of the operative (immutable, built by Lombok's {@code @Singular}). */
    @Singular("historyEntry")
    private final List<OperativeHistoryEntry> history;

    /** The reports of the personnel file (immutable, built by Lombok's {@code @Singular}). */
    @Singular("reportEntry")
    private final List<OperativeReportEntry> reports;

    /**
     * Creates a new, not yet persisted operative for the given namespace.
     *
     * @param nameSpace the namespace (owning player).
     * @param clock     the clock to read the creation time from.
     * @return a new operative with a fresh id.
     */
    public static Operative newFor(final String nameSpace, final Clock clock) {
        return newFor(DEFAULT_FACTION, nameSpace, clock);
    }

    /**
     * Creates a new, not yet persisted operative for the given faction and namespace.
     *
     * @param faction   the faction (tenant) slug.
     * @param nameSpace the namespace (owning player).
     * @param clock     the clock to read the creation time from.
     * @return a new operative with a fresh id.
     */
    public static Operative newFor(final String faction, final String nameSpace, final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return Operative.builder()
                .id(UUID.randomUUID())
                .faction(faction)
                .nameSpace(nameSpace)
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
     * @return the number of missions this operative has been on.
     */
    public int getNoOfMissions() {
        return history.size();
    }

    /**
     * @return the date of the last mission in the personnel file, if any.
     */
    public Optional<OffsetDateTime> lastMissionDate() {
        if (history.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(history.getLast().getMissionDate());
    }

    /**
     * @return the number of reports in the personnel file.
     */
    public int getNoOfReports() {
        return reports.size();
    }

    /**
     * @return the date of the last report in the personnel file, if any.
     */
    public Optional<OffsetDateTime> lastReportDate() {
        if (reports.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(reports.getLast().getReportDate());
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
     * Pseudonymizes (and retires) the operative: the namespace and name are replaced, description and portrait are
     * dropped. Faction, cosm, occupation, XP, money, notes and the personnel file (missions and reports) are kept.
     *
     * @param clock the clock to read the time from.
     * @return the pseudonymized copy of this operative.
     */
    public Operative pseudonymize(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder()
                .nameSpace(PSEUDONYM_NAMESPACE)
                .name(PSEUDONYM_PREFIX + id.toString().replace("-", ""))
                .description(null)
                .portraitUrl(null)
                .deleted(deleted == null ? now : deleted)
                .modified(now)
                .build();
    }
}
