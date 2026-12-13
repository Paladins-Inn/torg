/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeNamingPolicy;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Use cases for reading and changing operatives.
 *
 * @author klenkes74
 * @since 1.0.0
 */
@Slf4j
public final class OperativeService implements OperativeQuery, OperativeCommand {
    private final OperativePersistencePort persistence;
    private final OperativeNamingPolicy namingPolicy;
    private final Clock clock;

    /**
     * @param persistence  the persistence of the operatives.
     * @param namingPolicy the naming rules for operatives.
     * @param clock        the clock for creation and retirement times.
     */
    public OperativeService(
            final OperativePersistencePort persistence,
            final OperativeNamingPolicy namingPolicy,
            final Clock clock
    ) {
        this.persistence = Objects.requireNonNull(persistence, "persistence");
        this.namingPolicy = Objects.requireNonNull(namingPolicy, "namingPolicy");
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
    public Operative newOperative(final String owner) {
        log.debug("Preparing new operative. owner={}", owner);
        return Operative.newFor(owner, clock);
    }

    @Override
    public Operative save(final Operative operative, final OperativeCaller caller) {
        log.debug("Saving operative. operative={}, caller={}", operative.getId(), caller.name());

        Optional<Operative> stored = Optional.ofNullable(operative.getId()).flatMap(persistence::findById);
        // Ownership is checked against the submitted data and, for existing operatives, against the stored record,
        // so a foreign operative can not be changed by submitting its id with the caller's own namespace.
        authorize(operative, caller);
        stored.ifPresent(original -> authorize(original, caller));

        Operative toSave = caller.isPrivileged() ? operative : protectKnightData(operative, stored, caller);

        List<String> violations = namingPolicy.violations(toSave);
        if (!violations.isEmpty()) {
            log.info("Operative not saved: data is invalid. operative={}, errors={}", operative.getId(), violations);
            throw new InvalidOperativeException(violations);
        }

        Operative result = persistence.save(toSave);
        log.info("Operative saved. operative={}, caller={}", result.getId(), caller.name());
        return result;
    }

    /**
     * Players may only rename existing operatives. New operatives of players start without XP, money, history
     * and Delphi Council notes.
     */
    private Operative protectKnightData(
            final Operative operative, final Optional<Operative> stored, final OperativeCaller caller) {
        if (stored.isPresent()) {
            log.debug("Player may only change the name of an existing operative. operative={}", operative.getId());
            return stored.get().toBuilder().name(operative.getName()).build();
        }

        log.debug("Player creates a new operative. operative={}", operative.getId());
        return operative.toBuilder()
                .nameSpace(caller.name())
                .xp(0)
                .money(0)
                .notes(null)
                .clearHistory()
                .build();
    }

    @Override
    public Operative retire(final Operative operative, final OperativeCaller caller) {
        log.debug("Retiring operative. operative={}, caller={}", operative.getId(), caller.name());

        // Retire the stored state, not submitted data, so no other changes can be smuggled in.
        Operative target = Optional.ofNullable(operative.getId()).flatMap(persistence::findById).orElse(operative);
        authorize(target, caller);

        Operative result = persistence.save(target.retire(clock));
        log.info("Operative retired. operative={}, caller={}", result.getId(), caller.name());
        return result;
    }

    @Override
    public void delete(final Operative operative, final OperativeCaller caller) {
        log.debug("Deleting operative. operative={}, caller={}", operative.getId(), caller.name());

        Optional<Operative> stored = Optional.ofNullable(operative.getId()).flatMap(persistence::findById);
        if (stored.isEmpty()) {
            log.info("Operative not deleted: not found. operative={}", operative.getId());
            return;
        }
        authorize(stored.get(), caller);

        persistence.deleteById(stored.get().getId());
        log.info("Operative deleted. operative={}, caller={}", operative.getId(), caller.name());
    }

    private static void authorize(final Operative operative, final OperativeCaller caller) {
        if (!caller.isPrivileged() && !caller.owns(operative.getNameSpace())) {
            log.info("Operative access denied: not owned by the caller. caller={}, operative={}",
                    caller.name(), operative.getId());
            throw new OperativeAccessDeniedException(caller.name(), operative.getId());
        }
    }
}
