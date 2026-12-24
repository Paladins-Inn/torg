/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.ArbitrationEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.ArbitrationRepository;
import de.paladinsinn.torg.dcis.data.repository.ArbitrationSpecifications;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * JPA implementation of the {@link ArbitrationPersistencePort}: the arbitrations with their parties and their
 * arbitration-blocklists (ADR-060). The read methods fill the display names of the judge, the starter, and the
 * parties from the active user profiles.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaArbitrationPersistenceAdapter implements ArbitrationPersistencePort {
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "created").and(Sort.by("id"));

    @NonNull
    private final ArbitrationRepository repository;
    @NonNull
    private final ArbitrationEntityMapper mapper;
    @NonNull
    private final HistoryPersistencePort history;

    @Override
    public Optional<Arbitration> findById(final UUID id) {
        return repository.findById(id).map(entity -> named(List.of(mapper.toDomain(entity)))).map(List::getFirst);
    }

    @Override
    public Page<Arbitration> search(final ArbitrationFilter filter, final UUID viewer, final PageRequest request) {
        org.springframework.data.domain.Page<de.paladinsinn.torg.dcis.data.model.Arbitration> found =
                repository.findAll(ArbitrationSpecifications.arbitrations(filter, viewer),
                        CampaignPersistenceSupport.pageable(request, NEWEST_FIRST));
        List<Arbitration> items = named(found.getContent().stream().map(mapper::toDomain).toList());
        return new Page<>(items, request.page(), request.size(), found.getTotalElements());
    }

    @Override
    public List<Arbitration> findActiveByJudge(final UUID judge) {
        return named(repository.findByJudgeAndDeletedIsNullAndJudgmentIsNullOrderByCreatedAscIdAsc(judge).stream()
                .map(mapper::toDomain).toList());
    }

    @Override
    public Set<ArbitrationBlock> findActiveBlocksOf(final Collection<UUID> profiles) {
        if (profiles.isEmpty()) {
            return Set.of();
        }
        return new LinkedHashSet<>(repository.findActiveBlocksOf(profiles).stream().map(mapper::toDomain).toList());
    }

    @Override
    public Map<UUID, OffsetDateTime> lastJudgeAssignments(final Collection<UUID> judges) {
        if (judges.isEmpty()) {
            return Map.of();
        }
        Map<UUID, OffsetDateTime> result = new HashMap<>();
        for (Object[] row : repository.lastAssignments(judges)) {
            result.put((UUID) row[0], (OffsetDateTime) row[1]);
        }
        return result;
    }

    @Override
    @Transactional
    public Arbitration save(final Arbitration arbitration, final HistoryEntry entry) {
        // One transaction: the arbitration and the entry of its change are stored together or not at all (ADR-053).
        de.paladinsinn.torg.dcis.data.model.Arbitration stored;
        try {
            stored = store(arbitration);
        } catch (ObjectOptimisticLockingFailureException changed) {
            log.info("Arbitration not saved: changed by another user. id={}", arbitration.getId());
            throw new ConcurrentChangeException(HistoryOwnerType.ARBITRATION, arbitration.getId(),
                    arbitration.getVersion(), null);
        }
        history.append(entry);
        log.debug("Saved arbitration. id={}", stored.getId());
        return named(List.of(mapper.toDomain(stored))).getFirst();
    }

    private de.paladinsinn.torg.dcis.data.model.Arbitration store(final Arbitration arbitration) {
        Optional<de.paladinsinn.torg.dcis.data.model.Arbitration> existing =
                Optional.ofNullable(arbitration.getId()).flatMap(repository::findById);
        if (existing.isEmpty()) {
            return repository.saveAndFlush(mapper.toEntity(arbitration));
        }
        de.paladinsinn.torg.dcis.data.model.Arbitration entity = existing.get();
        Integer version = arbitration.getVersion();
        if (version != null && !version.equals(entity.getVersion())) {
            throw new ConcurrentChangeException(HistoryOwnerType.ARBITRATION, arbitration.getId(), version,
                    entity.getVersion());
        }
        mapper.update(arbitration, entity);
        return repository.saveAndFlush(entity);
    }

    /** Fills the display names of the judge, the starter, and the parties of the arbitrations in one query. */
    private List<Arbitration> named(final List<Arbitration> arbitrations) {
        Set<UUID> ids = new HashSet<>();
        for (Arbitration arbitration : arbitrations) {
            Stream.concat(Stream.of(arbitration.getJudge(), arbitration.getStartedBy()),
                    arbitration.getParties().stream().map(ArbitrationParty::getProfile)).filter(Objects::nonNull)
                    .forEach(ids::add);
        }
        if (ids.isEmpty()) {
            return arbitrations;
        }
        Map<UUID, String> names = new HashMap<>();
        for (Object[] row : repository.activeProfileNames(ids)) {
            names.put((UUID) row[0], (String) row[1]);
        }
        return arbitrations.stream().map(arbitration -> arbitration.toBuilder()
                .judgeName(names.get(arbitration.getJudge()))
                .startedByName(names.get(arbitration.getStartedBy()))
                .clearParties()
                .parties(arbitration.getParties().stream()
                        .map(party -> party.toBuilder().name(names.get(party.getProfile())).build()).toList())
                .build()).toList();
    }
}
