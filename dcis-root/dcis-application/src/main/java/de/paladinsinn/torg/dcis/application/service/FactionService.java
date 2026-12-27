/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionInUseException;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.FactionSlugTakenException;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.FactionEvent;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Use cases for reading and changing the factions (tenants, ADR-043). Reading is public, and a deleted faction looks
 * exactly like a missing one. Only {@code ORGA} and {@code ADMIN} create, change, and delete factions. The slug is set
 * at creation, never changes, and is never reused. Every change writes its history entry in the transaction of the
 * change (ADR-053).
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Slf4j
@RequiredArgsConstructor
public class FactionService implements FactionQuery, FactionCommand {
    @NonNull
    private final FactionPersistencePort persistence;
    @NonNull
    private final FactionNamingPolicy policy;
    @NonNull
    private final CatalogReferencePort catalog;
    /** The domain events of the changes; their listeners write the history (ADR-053) and send them (ADR-003). */
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    @Override
    public Optional<Faction> findById(final UUID id) {
        Optional<Faction> result = persistence.findById(id).filter(faction -> !faction.isDeleted());
        log.debug("Loaded faction. id={}, found={}", id, result.isPresent());
        return result;
    }

    @Override
    public Optional<Faction> findBySlug(final String slug) {
        Optional<Faction> result = persistence.findBySlug(slug).filter(faction -> !faction.isDeleted());
        log.debug("Loaded faction. slug={}, found={}", slug, result.isPresent());
        return result;
    }

    @Override
    public Page<Faction> list(final PageRequest request) {
        Page<Faction> result = persistence.findAllActive(request);
        log.debug("Loaded page of factions. page={}/{}, total={}",
                result.page(), result.totalPages(), result.totalElements());
        return result;
    }

    @Override
    public Faction create(final Faction faction, final String historyEntry, final OperativeCaller caller) {
        log.debug("Creating faction. slug={}, caller={}", faction.getSlug(), caller.logId());
        authorize(faction.getId(), caller);

        // Only slug, name, description, cosm, and system name come from the request; id and timestamps are new. A
        // missing cosm is the default cosm, and the Codex ID always follows from the slug of the cosm.
        String cosm = faction.getCosm() == null || faction.getCosm().isBlank() ? Faction.DEFAULT_COSM
                : faction.getCosm();
        Faction toSave = Faction.newFor(faction.getSlug(), faction.getName(), faction.getDescription(), cosm,
                catalog.cosmId(cosm).orElse(null), faction.getSystemName(), clock);
        validate(toSave, historyEntry);
        if (persistence.slugExists(toSave.getSlug())) {
            log.info("Faction not created: slug taken. slug={}, caller={}", toSave.getSlug(), caller.logId());
            throw new FactionSlugTakenException(toSave.getSlug());
        }

        Faction result = persistence.save(toSave);
        publish(DcisChange.CREATED, result, HistoryOwner.of(toSave), HistoryAction.CREATED, historyEntry, caller);
        log.info("Faction created. faction={}, slug={}, caller={}", toSave.getId(), toSave.getSlug(), caller.logId());
        return result;
    }

    @Override
    public Faction update(
            final UUID id, final String name, final String description, final String systemName,
            final String historyEntry,
            final OperativeCaller caller) {
        return update(id, null, name, description, systemName, historyEntry, caller);
    }

    @Override
    public Faction update(
            final UUID id, final Integer version, final String name, final String description,
            final String systemName, final String historyEntry, final OperativeCaller caller) {
        log.debug("Changing faction. id={}, caller={}", id, caller.logId());
        authorize(id, caller);
        return change(requireById(id), version, name, description, systemName, historyEntry, caller);
    }

    @Override
    public Faction updateBySlug(
            final String slug, final String name, final String description, final String systemName,
            final String historyEntry,
            final OperativeCaller caller) {
        return updateBySlug(slug, null, name, description, systemName, historyEntry, caller);
    }

    @Override
    public Faction updateBySlug(
            final String slug, final Integer version, final String name, final String description,
            final String systemName, final String historyEntry, final OperativeCaller caller) {
        log.debug("Changing faction. slug={}, caller={}", slug, caller.logId());
        authorize(null, caller);
        return change(requireBySlug(slug), version, name, description, systemName, historyEntry, caller);
    }

    private Faction change(
            final Faction stored, final Integer version, final String name, final String description,
            final String systemName, final String historyEntry, final OperativeCaller caller) {
        // The version the user opened has to be the stored one (optimistic locking, to-do 37). Without a version the
        // stored one counts; the persistence compares it again when it saves.
        if (version != null && !version.equals(stored.getVersion())) {
            log.info("Faction not changed: changed by another user. faction={}, expected={}, actual={}",
                    stored.getId(), version, stored.getVersion());
            throw new ConcurrentChangeException(HistoryOwnerType.FACTION, stored.getId(), version,
                    stored.getVersion());
        }
        // The slug never changes: only name, description, and system name are taken from the request; the cosm stays too (ADR-043).
        Faction toSave = stored.withDetails(name, description, systemName, clock);
        validate(toSave, historyEntry);

        Faction result = persistence.save(toSave);
        publish(DcisChange.UPDATED, result, HistoryOwner.of(toSave), HistoryAction.MODIFIED, historyEntry, caller);
        log.info("Faction changed. faction={}, slug={}, caller={}", toSave.getId(), toSave.getSlug(), caller.logId());
        return result;
    }

    @Override
    public void delete(final UUID id, final OperativeCaller caller) {
        log.debug("Deleting faction. id={}, caller={}", id, caller.logId());
        authorize(id, caller);
        remove(requireById(id), caller);
    }

    @Override
    public void deleteBySlug(final String slug, final OperativeCaller caller) {
        log.debug("Deleting faction. slug={}, caller={}", slug, caller.logId());
        authorize(null, caller);
        remove(requireBySlug(slug), caller);
    }

    private void remove(final Faction stored, final OperativeCaller caller) {
        long operatives = persistence.countActiveOperatives(stored.getSlug());
        if (operatives > 0) {
            log.info("Faction not deleted: active operatives. slug={}, operatives={}", stored.getSlug(), operatives);
            throw new FactionInUseException(stored.getSlug(), operatives);
        }

        Faction saved = persistence.save(stored.delete(clock));
        publish(DcisChange.DELETED, saved, HistoryOwner.of(stored), HistoryAction.DELETED, null, caller);
        log.info("Faction deleted. faction={}, slug={}, caller={}", stored.getId(), stored.getSlug(), caller.logId());
    }

    /** Publishes the domain event of a change; its listener writes the history entry in this transaction. */
    private void publish(
            final DcisChange change, final Faction changed, final HistoryOwner owner, final HistoryAction action,
            final String text, final OperativeCaller caller) {
        events.publish(new FactionEvent(change, changed, EventHistory.of(caller.profileId(), text,
                HistoryEntries.change(owner, action))));
    }

    private void validate(final Faction faction, final String historyEntry) {
        List<Violation> violations = new ArrayList<>(policy.violationsOf(faction));
        if (faction.getCosmId() == null) {
            violations.add(Violation.of("cosm", Violation.UNKNOWN_COSM, faction.getCosm()));
        }
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            log.info("Faction not saved: data is invalid. slug={}, errors={}", faction.getSlug(), violations);
            throw InvalidFactionException.of(violations);
        }
    }

    private Faction requireById(final UUID id) {
        return findById(id).orElseThrow(() -> {
            log.info("Faction not found. id={}", id);
            return new FactionNotFoundException(id);
        });
    }

    private Faction requireBySlug(final String slug) {
        return findBySlug(slug).orElseThrow(() -> {
            log.info("Faction not found. slug={}", slug);
            return new FactionNotFoundException(slug);
        });
    }

    private static void authorize(final UUID id, final OperativeCaller caller) {
        if (!caller.isPrivileged()) {
            log.info("Faction change denied: the caller is not privileged. caller={}, faction={}", caller.logId(), id);
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
    }
}
