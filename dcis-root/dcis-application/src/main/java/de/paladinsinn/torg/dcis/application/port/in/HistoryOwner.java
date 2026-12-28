/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Report;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * The data object a history belongs to (ADR-053).
 *
 * @param type       the kind of the data object.
 * @param id         the id of the data object.
 * @param controller the id of the user profile that controls the data object (for an operative: its owner); may see
 *                   its private entries. {@code null} if nobody controls it.
 * @param controllerSince the time since which the user controls the data object: the user reads private entries only
 *                   from then on, apart from the own and the legal ones, and sees no creator of older entries. {@code
 *                   null} without such a limit.
 * @param sinceUnknown whether the limit exists but its time is unknown, so the user controls the history only if the
 *                   history shows that nobody controlled the data object before (ADR-053).
 */
public record HistoryOwner(HistoryOwnerType type, UUID id, UUID controller, OffsetDateTime controllerSince,
                           boolean sinceUnknown) {
    /**
     * Validates the owner.
     *
     * @param type       the kind of the data object.
     * @param id         the id of the data object.
     * @param controller the user who controls the data object.
     * @param controllerSince the time since which the user controls it.
     * @param sinceUnknown    whether this time is unknown.
     */
    public HistoryOwner {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(id, "id");
    }

    /**
     * A data object whose controlling user reads its whole history.
     *
     * @param type       the kind of the data object.
     * @param id         the id of the data object.
     * @param controller the user who controls the data object; {@code null} if nobody controls it.
     */
    // Explicit constructor: it is a record overload that fills the omitted component.
    public HistoryOwner(final HistoryOwnerType type, final UUID id, final UUID controller) {
        this(type, id, controller, null, false);
    }

    /**
     * @param operative the operative.
     * @return the operative as owner of its history; the user profile that owns the operative controls it only
     *         from the time on since which it owns the operative (ADR-041).
     */
    public static HistoryOwner of(final Operative operative) {
        return new HistoryOwner(HistoryOwnerType.OPERATIVE, operative.getId(), operative.getOwner(),
                operative.getOwnerSince(), operative.getOwner() != null && operative.getOwnerSince() == null);
    }

    /**
     * Nobody controls a faction: only {@code ORGA} and {@code ADMIN} change factions, and they read every entry anyway
     * (ADR-053). The faction stores no creator, so a controller could not be derived on later reads either.
     *
     * @param faction the faction.
     * @return the faction as owner of its history; nobody controls it.
     */
    public static HistoryOwner of(final Faction faction) {
        return new HistoryOwner(HistoryOwnerType.FACTION, faction.getId(), null);
    }

    /**
     * Nobody controls a mission: {@code ORGA}, {@code JUDGE}, and {@code ADMIN} manage missions, and they read every
     * entry anyway (ADR-053).
     *
     * @param mission the mission.
     * @return the mission as owner of its history; nobody controls it.
     */
    public static HistoryOwner of(final Mission mission) {
        return new HistoryOwner(HistoryOwnerType.MISSION, mission.getId(), null);
    }

    /**
     * @param briefing the briefing.
     * @return the briefing as owner of its history; its commander controls it.
     */
    public static HistoryOwner of(final Briefing briefing) {
        return new HistoryOwner(HistoryOwnerType.BRIEFING, briefing.getId(), briefing.getCommander());
    }

    /**
     * Nobody controls a note to operatives: {@code ORGA} and {@code ADMIN} change notes, and they read every entry
     * anyway (ADR-053).
     *
     * @param note the note.
     * @return the note as owner of its history; nobody controls it.
     */
    public static HistoryOwner of(final NoteToOperatives note) {
        return new HistoryOwner(HistoryOwnerType.NOTE_TO_OPERATIVE, note.getId(), null);
    }

    /**
     * @param report the report.
     * @return the report as owner of its history; its commander controls it.
     */
    public static HistoryOwner of(final Report report) {
        return new HistoryOwner(HistoryOwnerType.REPORT, report.getId(), report.getCommander());
    }

    /**
     * @param debrief  the debrief.
     * @param briefing the briefing of the debrief.
     * @return the debrief as owner of its history; the commander of its briefing controls it.
     */
    public static HistoryOwner of(final Debrief debrief, final Briefing briefing) {
        return new HistoryOwner(HistoryOwnerType.DEBRIEF, debrief.getId(), briefing.getCommander());
    }

    /**
     * Nobody controls an arbitration: {@code JUDGE} and {@code ADMIN}, who handle arbitrations, read every entry anyway
     * (ADR-053, ADR-060).
     *
     * @param arbitration the arbitration.
     * @return the arbitration as owner of its history; nobody controls it.
     */
    public static HistoryOwner of(final Arbitration arbitration) {
        return new HistoryOwner(HistoryOwnerType.ARBITRATION, arbitration.getId(), null);
    }
}
