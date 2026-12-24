/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.DecisionPointEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.DecisionPointRepository;
import de.paladinsinn.torg.dcis.data.repository.DecisionPointSpecifications;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link DecisionPointPersistencePort}: the decision points of the campaign (ADR-062).
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaDecisionPointPersistenceAdapter implements DecisionPointPersistencePort {
    private static final Sort LATEST_TARGET =
            Sort.by(Sort.Direction.DESC, "target").and(Sort.by("name")).and(Sort.by("id"));

    @NonNull
    private final DecisionPointRepository repository;
    @NonNull
    private final DecisionPointEntityMapper mapper;
    @NonNull
    private final HistoryPersistencePort history;

    @Override
    public Optional<DecisionPoint> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Page<DecisionPoint> search(final DecisionPointFilter filter, final boolean ratedOnly,
                                      final OffsetDateTime now, final PageRequest request) {
        return CampaignPersistenceSupport.page(repository.findAll(
                DecisionPointSpecifications.search(filter, ratedOnly, now),
                CampaignPersistenceSupport.pageable(request, LATEST_TARGET)), request, mapper::toDomain);
    }

    @Override
    @Transactional
    public DecisionPoint save(final DecisionPoint point, final HistoryEntry entry) {
        // One transaction: the decision point and the entry of its change are stored together or not at all (ADR-053).
        Optional<de.paladinsinn.torg.dcis.data.model.DecisionPoint> existing =
                Optional.ofNullable(point.getId()).flatMap(repository::findById);
        de.paladinsinn.torg.dcis.data.model.DecisionPoint entity;
        if (existing.isPresent()) {
            entity = existing.get();
            // Optimistic locking: a stored decision point with another version than the one the change was read with
            // was changed by another user in the meantime; the old state must not overwrite it.
            if (point.getVersion() != null && !point.getVersion().equals(entity.getVersion())) {
                log.info("Decision point not saved: changed by another user. id={}, expected={}, actual={}",
                        entity.getId(), point.getVersion(), entity.getVersion());
                throw new ConcurrentChangeException(HistoryOwnerType.DECISION_POINT, entity.getId(),
                        point.getVersion(), entity.getVersion());
            }
            mapper.transfer(point, entity);
        } else {
            entity = mapper.toEntity(point);
        }
        DecisionPoint result;
        try {
            result = mapper.toDomain(repository.saveAndFlush(entity));
        } catch (ObjectOptimisticLockingFailureException changed) {
            // Another transaction committed a change after the entity was read in this one (@Version of DcisEntity).
            log.info("Decision point not saved: changed by another user while saving. id={}", entity.getId());
            throw new ConcurrentChangeException(HistoryOwnerType.DECISION_POINT, entity.getId(), point.getVersion(),
                    null);
        }
        history.append(entry);
        log.debug("Saved decision point. id={}", result.getId());
        return result;
    }
}
