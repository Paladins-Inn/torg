/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.PersonnelFileEntry;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.OperativeProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Use cases for reading and changing operatives. The faction (tenant) is an explicit parameter of the tenant-scoped
 * methods; an operative of another faction is reported as not found.
 *
 * @author klenkes74
 * @since 1.0.0
 */
@Slf4j
public final class OperativeService implements OperativeQuery, OperativeCommand {
    private final OperativePersistencePort persistence;
    private final CatalogReferencePort catalog;
    private final OperativePortraitPort portraits;
    private final OperativeNamingPolicy namingPolicy;
    private final OperativeProfilePolicy profilePolicy;
    private final HistoryService history;
    private final Clock clock;

    /**
     * @param persistence   the persistence of the operatives.
     * @param catalog       the known factions and cosms.
     * @param portraits     the stored portrait images.
     * @param namingPolicy  the naming rules for operatives.
     * @param profilePolicy the profile rules for operatives.
     * @param history       the history of the operatives (ADR-053).
     * @param clock         the clock for creation and retirement times.
     */
    public OperativeService(
            final OperativePersistencePort persistence,
            final CatalogReferencePort catalog,
            final OperativePortraitPort portraits,
            final OperativeNamingPolicy namingPolicy,
            final OperativeProfilePolicy profilePolicy,
            final HistoryService history,
            final Clock clock
    ) {
        this.persistence = Objects.requireNonNull(persistence, "persistence");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.portraits = Objects.requireNonNull(portraits, "portraits");
        this.namingPolicy = Objects.requireNonNull(namingPolicy, "namingPolicy");
        this.profilePolicy = Objects.requireNonNull(profilePolicy, "profilePolicy");
        this.history = Objects.requireNonNull(history, "history");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public Optional<Operative> findById(final UUID id) {
        log.debug("Loading operative. id={}", id);
        Optional<Operative> result = persistence.findById(id);
        log.debug("Loaded operative. id={}, found={}", id, result.isPresent());
        return result;
    }

    @Override
    public Optional<Operative> findById(final String faction, final UUID id) {
        return findById(id).filter(operative -> faction.equals(operative.getFaction()));
    }

    @Override
    public Optional<Operative> findByIdForRequest(final UUID id, final String requestedFaction) {
        // The stored operative determines the tenant; a request naming another faction gets no hint that it exists.
        Optional<Operative> result = findById(id)
                .filter(operative -> catalog.isKnownFaction(operative.getFaction()))
                .filter(operative -> requestedFaction == null || requestedFaction.equals(operative.getFaction()));
        log.debug("Resolved operative of the request. operative={}, requestedFaction={}, found={}",
                id, requestedFaction, result.isPresent());
        return result;
    }

    @Override
    public Page<PersonnelFileEntry> personnelFile(
            final UUID id,
            final String requestedFaction,
            final PersonnelFileEntry.Kind kind,
            final boolean includeDeleted,
            final PageRequest request,
            final OperativeCaller caller) {
        Operative operative = findByIdForRequest(id, requestedFaction)
                .orElseThrow(() -> new OperativeNotFoundException(requestedFaction, id));
        boolean deleted = DeletedEntries.require(includeDeleted, caller, id);
        List<PersonnelFileEntry> entries = Stream.concat(
                        operative.getHistory().stream().map(PersonnelFileEntry::of),
                        operative.getReports().stream().map(PersonnelFileEntry::of))
                .filter(entry -> kind == null || entry.kind() == kind)
                .filter(entry -> deleted || entry.deleted() == null)
                .sorted(PersonnelFileEntry.NEWEST_FIRST)
                .toList();
        int from = (int) Math.min((long) request.page() * request.size(), entries.size());
        int to = Math.min(from + request.size(), entries.size());
        log.debug("Loaded personnel file. operative={}, kind={}, includeDeleted={}, total={}",
                id, kind, deleted, entries.size());
        return new Page<>(entries.subList(from, to), request.page(), request.size(), entries.size());
    }

    @Override
    public Optional<Operative> findActiveById(final UUID id) {
        return findById(id).filter(operative -> !operative.isRetired());
    }

    @Override
    public List<Operative> findByOwner(final String owner) {
        log.debug("Loading operatives of owner. owner={}", owner);
        List<Operative> result = persistence.findByNameSpace(owner);
        log.debug("Loaded operatives of owner. owner={}, count={}", owner, result.size());
        return result;
    }

    @Override
    public Page<Operative> findByOwner(final String owner, final PageRequest request) {
        log.debug("Loading page of operatives of owner. owner={}, page={}, size={}",
                owner, request.page(), request.size());
        Page<Operative> result = persistence.findByNameSpace(owner, request);
        log.debug("Loaded page of operatives of owner. owner={}, page={}/{}, total={}",
                owner, result.page(), result.totalPages(), result.totalElements());
        return result;
    }

    @Override
    public Page<Operative> findAll(final PageRequest request) {
        log.debug("Loading page of operatives. page={}, size={}", request.page(), request.size());
        Page<Operative> result = persistence.findAll(request);
        log.debug("Loaded page of operatives. page={}/{}, total={}",
                result.page(), result.totalPages(), result.totalElements());
        return result;
    }

    @Override
    public Page<Operative> search(final String faction, final OperativeFilter filter, final PageRequest request) {
        log.debug("Searching operatives. faction={}, page={}, size={}", faction, request.page(), request.size());
        Page<Operative> result = persistence.search(faction, filter, request);
        log.debug("Searched operatives. faction={}, page={}/{}, total={}",
                faction, result.page(), result.totalPages(), result.totalElements());
        return result;
    }

    @Override
    public Operative newOperative(final String owner) {
        log.debug("Preparing new operative. owner={}", owner);
        return Operative.newFor(owner, clock);
    }

    @Override
    public Operative newOperative(final String faction, final String owner) {
        log.debug("Preparing new operative. faction={}, owner={}", faction, owner);
        return Operative.newFor(faction, owner, clock);
    }

    @Override
    public Operative save(final Operative operative, final OperativeCaller caller) {
        log.debug("Saving operative. operative={}, caller={}", operative.getId(), caller.name());
        return store(operative.getFaction(), false, operative, storedOf(operative), null, caller);
    }

    @Override
    public Operative save(final String faction, final Operative operative, final OperativeCaller caller) {
        return save(faction, operative, null, caller);
    }

    @Override
    public Operative save(
            final String faction, final Operative operative, final String historyEntry, final OperativeCaller caller) {
        log.debug("Saving operative. faction={}, operative={}, caller={}", faction, operative.getId(), caller.name());

        if (!catalog.isKnownFaction(faction)) {
            log.info("Operative not saved: unknown faction. faction={}", faction);
            throw new UnknownFactionException(faction);
        }

        Optional<Operative> stored = storedOf(operative);
        if (stored.isPresent() && !faction.equals(stored.get().getFaction())) {
            // Same reaction as for a missing operative: no hint that the id exists in another faction.
            log.info("Operative not saved: belongs to another faction. faction={}, operative={}",
                    faction, operative.getId());
            throw new OperativeNotFoundException(faction, operative.getId());
        }

        return store(faction, true, operative, stored, historyEntry, caller);
    }

    private Optional<Operative> storedOf(final Operative operative) {
        return Optional.ofNullable(operative.getId()).flatMap(persistence::findById);
    }

    private Operative store(
            final String faction,
            final boolean tenantScoped,
            final Operative operative,
            final Optional<Operative> stored,
            final String historyEntry,
            final OperativeCaller caller
    ) {
        // Ownership is checked against the submitted data and, for existing operatives, against the stored record,
        // so a foreign operative can not be changed by submitting its id with the caller's own namespace.
        authorize(operative, caller);
        stored.ifPresent(original -> authorize(original, caller));

        Operative toSave = withId(stored
                .map(original -> caller.isPrivileged() ? privilegedUpdate(operative, original)
                        : playerUpdate(operative, original))
                .orElseGet(() -> createFor(faction, operative, caller)));

        List<Violation> violations = new ArrayList<>(namingPolicy.violationsOf(toSave));
        violations.addAll(profilePolicy.violationsOf(toSave));
        if (tenantScoped && toSave.getCosm() != null && !catalog.isKnownCosm(toSave.getCosm())) {
            violations.add(Violation.of("cosm", Violation.UNKNOWN_COSM, toSave.getCosm()));
        }
        violations.addAll(history.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            log.info("Operative not saved: data is invalid. operative={}, errors={}", operative.getId(), violations);
            throw InvalidOperativeException.of(violations);
        }

        // The entry of the change is stored in the transaction of the change (ADR-053).
        HistoryAction action = stored.isPresent() ? HistoryAction.MODIFIED : HistoryAction.CREATED;
        Operative result = persistence.save(toSave,
                history.entryFor(HistoryOwner.of(toSave), action, historyEntry, caller));
        stored.filter(original -> original.getPortraitUrl() != null
                        && !original.getPortraitUrl().equals(toSave.getPortraitUrl()))
                .ifPresent(original -> portraits.delete(original.getPortraitUrl(), original.getNameSpace()));
        log.info("Operative saved. operative={}, caller={}", result.getId(), caller.name());
        return result;
    }

    /** Privileged callers change everything except faction and namespace (and the lifecycle timestamps). */
    private static Operative privilegedUpdate(final Operative operative, final Operative stored) {
        return operative.toBuilder()
                .faction(stored.getFaction())
                .nameSpace(stored.getNameSpace())
                .created(stored.getCreated())
                .deleted(stored.getDeleted())
                .build();
    }

    /** Players may only change name, description, cosm, occupation and portrait of existing operatives. */
    private static Operative playerUpdate(final Operative operative, final Operative stored) {
        log.debug("Player may only change the profile of an existing operative. operative={}", operative.getId());
        return stored.toBuilder()
                .name(operative.getName())
                .description(operative.getDescription())
                .cosm(operative.getCosm())
                .occupation(operative.getOccupation())
                .portraitUrl(operative.getPortraitUrl())
                .build();
    }

    /**
     * New operatives belong to the faction. New operatives of players start without XP, money, missions, reports and
     * Delphi Council notes and in the namespace of the player.
     */
    private static Operative createFor(
            final String faction, final Operative operative, final OperativeCaller caller) {
        Operative.OperativeBuilder builder = operative.toBuilder().faction(faction);
        if (caller.isPrivileged()) {
            return builder.build();
        }

        log.debug("Player creates a new operative. operative={}", operative.getId());
        return builder
                .nameSpace(caller.name())
                .xp(0)
                .money(0)
                .notes(null)
                .clearHistory()
                .clearReports()
                .build();
    }

    @Override
    public Operative retire(final Operative operative, final OperativeCaller caller) {
        log.debug("Retiring operative. operative={}, caller={}", operative.getId(), caller.name());

        // Retire the stored state, not submitted data, so no other changes can be smuggled in.
        Operative target = storedOf(operative).orElse(operative);
        return retireStored(target, caller);
    }

    @Override
    public Operative retire(final String faction, final UUID id, final OperativeCaller caller) {
        log.debug("Retiring operative. faction={}, operative={}, caller={}", faction, id, caller.name());
        return retireStored(require(faction, id), caller);
    }

    private Operative retireStored(final Operative operative, final OperativeCaller caller) {
        authorize(operative, caller);
        Operative target = withId(operative);

        Operative result = persistence.save(target.retire(clock),
                history.entryFor(HistoryOwner.of(target), HistoryAction.RETIRED, null, caller));
        log.info("Operative retired. operative={}, caller={}", result.getId(), caller.name());
        return result;
    }

    @Override
    public Operative pseudonymize(final String faction, final UUID id, final OperativeCaller caller) {
        log.debug("Pseudonymizing operative. faction={}, operative={}, caller={}", faction, id, caller.name());
        return pseudonymizeStored(require(faction, id), caller);
    }

    @Override
    public void delete(final Operative operative, final OperativeCaller caller) {
        log.debug("Deleting operative. operative={}, caller={}", operative.getId(), caller.name());

        Optional<Operative> stored = storedOf(operative);
        if (stored.isEmpty()) {
            log.info("Operative not deleted: not found. operative={}", operative.getId());
            return;
        }

        pseudonymizeStored(stored.get(), caller);
    }

    private Operative pseudonymizeStored(final Operative target, final OperativeCaller caller) {
        authorize(target, caller);

        // The entries of the former owner lose the namespace in the same transaction (ADR-053).
        HistoryService.Pseudonymization changes =
                history.pseudonymizationOf(HistoryOwner.of(target), Operative.PSEUDONYM_NAMESPACE, caller);
        Operative result = persistence.pseudonymize(target.pseudonymize(clock), changes.entry(), changes.rewrite());
        Optional.ofNullable(target.getPortraitUrl()).ifPresent(url -> portraits.delete(url, target.getNameSpace()));
        log.info("Operative pseudonymized. operative={}, caller={}", result.getId(), caller.name());
        return result;
    }

    private Operative require(final String faction, final UUID id) {
        return findById(faction, id).orElseThrow(() -> {
            log.info("Operative not found. faction={}, operative={}", faction, id);
            return new OperativeNotFoundException(faction, id);
        });
    }

    /**
     * The history entry names its operative, so an operative gets its id before it is stored (the persistence would
     * assign one otherwise).
     */
    private static Operative withId(final Operative operative) {
        return operative.getId() != null ? operative : operative.toBuilder().id(UUID.randomUUID()).build();
    }

    private static void authorize(final Operative operative, final OperativeCaller caller) {
        if (!caller.isPrivileged() && !caller.owns(operative.getNameSpace())) {
            log.info("Operative access denied: not owned by the caller. caller={}, operative={}",
                    caller.name(), operative.getId());
            throw new OperativeAccessDeniedException(caller.name(), operative.getId());
        }
    }
}
