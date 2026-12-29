/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.MissionEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.CampaignSpecifications;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link MissionPersistencePort}: the missions.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaMissionPersistenceAdapter implements MissionPersistencePort {
    private static final Sort LATEST_START =
            CampaignPersistenceSupport.latestCed().and(Sort.by(Sort.Direction.DESC, "start")).and(Sort.by("name")).and(Sort.by("id"));

    @NonNull
    private final MissionRepository repository;
    @NonNull
    private final MissionEntityMapper mapper;

    @Override
    public Optional<Mission> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<Mission> findByIds(final Collection<UUID> ids) {
        return repository.findAllById(ids).stream().map(mapper::toDomain).toList();
    }

    @Override
    public Page<Mission> search(final String faction, final MissionFilter filter, final boolean publishedOnly,
                                final PageRequest request) {
        return CampaignPersistenceSupport.page(repository.findAll(
                CampaignSpecifications.missions(faction, filter, publishedOnly),
                CampaignPersistenceSupport.pageable(request, LATEST_START)), request, mapper::toDomain);
    }

    @Override
    @Transactional
    public Mission save(final Mission model) {
        Mission result = mapper.toDomain(CampaignPersistenceSupport.store(HistoryOwnerType.MISSION,
                model.getId(), repository,
                () -> mapper.toEntity(model), entity -> mapper.update(model, entity)));
        log.debug("Saved mission. id={}", result.getId());
        return result;
    }
}
