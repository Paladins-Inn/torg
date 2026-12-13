/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.CosmReference;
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
@ToString(of = {"id", "nameSpace", "name", "cosm", "xp", "money", "deleted"})
public final class Operative {
    /** Core Earth from the Torg Codex catalog; the default cosm of new operatives. */
    public static final CosmReference CORE_EARTH =
            new CosmReference(UUID.fromString("f56ffdc1-8637-4ebb-835f-4a39e24f21da"), "Core Earth");

    private final UUID id;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    /** Set when the operative has been retired. */
    private final OffsetDateTime deleted;

    /** The namespace (owning player) this operative belongs to. */
    private final String nameSpace;
    /** The name of the operative. Needs to be unique within the namespace. */
    private final String name;

    /** The cosm this operative is from. */
    @Builder.Default
    private final CosmReference cosm = CORE_EARTH;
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

    /**
     * Creates a new, not yet persisted operative for the given namespace.
     *
     * @param nameSpace the namespace (owning player).
     * @param clock     the clock to read the creation time from.
     * @return a new operative with a fresh id.
     */
    public static Operative newFor(final String nameSpace, final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return Operative.builder()
                .id(UUID.randomUUID())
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
}
