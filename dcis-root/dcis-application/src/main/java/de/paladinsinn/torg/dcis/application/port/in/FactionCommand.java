/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Faction;

import java.util.UUID;

/**
 * Driving port: changing factions (ADR-043). Only privileged callers ({@code ORGA}, {@code ADMIN}) change factions.
 * Every change writes a history entry in the transaction of the change (ADR-053). The variants by id and by slug do the
 * same; the adapter picks the variant that matches the request.
 */
public interface FactionCommand {
    /**
     * Creates a faction with the default text of the history entry ({@code Created faction}).
     *
     * @param faction the faction to create; only slug, name, description, cosm, and system name are used.
     * @param caller  the caller creating the faction.
     * @return the created faction.
     * @throws OperativeAccessDeniedException if the caller is not privileged.
     * @throws InvalidFactionException        if the faction violates the rules.
     * @throws FactionSlugTakenException      if a faction, deleted ones included, has the slug.
     */
    default Faction create(Faction faction, OperativeCaller caller) {
        return create(faction, null, caller);
    }

    /**
     * Creates a faction and writes the history entry with the text of the user (ADR-053).
     *
     * @param faction      the faction to create; only slug, name, description, cosm, and system name are used.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       the caller creating the faction.
     * @return the created faction.
     * @throws OperativeAccessDeniedException if the caller is not privileged.
     * @throws InvalidFactionException        if the faction or the text violates the rules.
     * @throws FactionSlugTakenException      if a faction, deleted ones included, has the slug.
     */
    Faction create(Faction faction, String historyEntry, OperativeCaller caller);

    /**
     * Changes name, description, and system name of a faction; slug and cosm never change.
     *
     * @param id           the id of the faction.
     * @param name         the new name.
     * @param description  the new description, may be {@code null}.
     * @param systemName   the new system name, {@code null} or blank for the default.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       the caller changing the faction.
     * @return the changed faction.
     * @throws OperativeAccessDeniedException if the caller is not privileged.
     * @throws FactionNotFoundException       if the faction does not exist or has been deleted.
     * @throws InvalidFactionException        if the data or the text violates the rules.
     */
    Faction update(UUID id, String name, String description, String systemName, String historyEntry,
                   OperativeCaller caller);

    /**
     * Changes a faction like {@link #update(UUID, String, String, String, String, OperativeCaller)}.
     *
     * @param slug         the slug of the faction.
     * @param name         the new name.
     * @param description  the new description, may be {@code null}.
     * @param systemName   the new system name, {@code null} or blank for the default.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       the caller changing the faction.
     * @return the changed faction.
     * @throws OperativeAccessDeniedException if the caller is not privileged.
     * @throws FactionNotFoundException       if the faction does not exist or has been deleted.
     * @throws InvalidFactionException        if the data or the text violates the rules.
     */
    Faction updateBySlug(String slug, String name, String description, String systemName, String historyEntry,
                         OperativeCaller caller);

    /**
     * Changes a faction like {@link #update(UUID, String, String, String, String, OperativeCaller)}, but only if it is
     * still in the version the user opened (optimistic locking, to-do 37). The version is never shown to the user; the
     * form carries it back hidden.
     *
     * @param id           the id of the faction.
     * @param version      the version the user opened; {@code null} to compare with the state the use case reads.
     * @param name         the new name.
     * @param description  the new description, may be {@code null}.
     * @param systemName   the new system name, {@code null} or blank for the default.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       the caller changing the faction.
     * @return the changed faction.
     * @throws OperativeAccessDeniedException if the caller is not privileged.
     * @throws FactionNotFoundException       if the faction does not exist or has been deleted.
     * @throws InvalidFactionException        if the data or the text violates the rules.
     * @throws ConcurrentChangeException      if the faction was changed by another user in the meantime.
     */
    Faction update(UUID id, Integer version, String name, String description, String systemName, String historyEntry,
                   OperativeCaller caller);

    /**
     * Changes a faction like {@link #update(UUID, Integer, String, String, String, String, OperativeCaller)}.
     *
     * @param slug         the slug of the faction.
     * @param version      the version the user opened; {@code null} to compare with the state the use case reads.
     * @param name         the new name.
     * @param description  the new description, may be {@code null}.
     * @param systemName   the new system name, {@code null} or blank for the default.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       the caller changing the faction.
     * @return the changed faction.
     * @throws OperativeAccessDeniedException if the caller is not privileged.
     * @throws FactionNotFoundException       if the faction does not exist or has been deleted.
     * @throws InvalidFactionException        if the data or the text violates the rules.
     * @throws ConcurrentChangeException      if the faction was changed by another user in the meantime.
     */
    Faction updateBySlug(String slug, Integer version, String name, String description, String systemName,
                         String historyEntry, OperativeCaller caller);

    /**
     * Deletes a faction (soft delete); its slug stays taken.
     *
     * @param id     the id of the faction.
     * @param caller the caller deleting the faction.
     * @throws OperativeAccessDeniedException if the caller is not privileged.
     * @throws FactionNotFoundException       if the faction does not exist or has been deleted.
     * @throws FactionInUseException          if active operatives belong to the faction.
     */
    void delete(UUID id, OperativeCaller caller);

    /**
     * Deletes a faction like {@link #delete(UUID, OperativeCaller)}.
     *
     * @param slug   the slug of the faction.
     * @param caller the caller deleting the faction.
     * @throws OperativeAccessDeniedException if the caller is not privileged.
     * @throws FactionNotFoundException       if the faction does not exist or has been deleted.
     * @throws FactionInUseException          if active operatives belong to the faction.
     */
    void deleteBySlug(String slug, OperativeCaller caller);
}
