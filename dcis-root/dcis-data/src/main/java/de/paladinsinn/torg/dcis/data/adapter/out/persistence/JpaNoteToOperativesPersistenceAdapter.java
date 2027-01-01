/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.NoteToOperativesPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.NoteToOperativesEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.CampaignSpecifications;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link NoteToOperativesPersistencePort}: the notes to operatives.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaNoteToOperativesPersistenceAdapter implements NoteToOperativesPersistencePort {
    private static final Sort LATEST_PUBLISHED =
            CampaignPersistenceSupport.latestCed().and(Sort.by(Sort.Direction.DESC, "publishDate")).and(Sort.by("name")).and(Sort.by("id"));

    @NonNull
    private final NoteToOperativesRepository repository;
    @NonNull
    private final NoteToOperativesEntityMapper mapper;

    @Override
    public Optional<NoteToOperatives> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<NoteToOperatives> findByIds(final Collection<UUID> ids) {
        return repository.findAllById(ids).stream().map(mapper::toDomain).toList();
    }

    @Override
    public Page<NoteToOperatives> search(final String faction, final NoteToOperativesFilter filter,
                                         final OffsetDateTime publishedBefore, final PageRequest request) {
        return CampaignPersistenceSupport.page(repository.findAll(
                CampaignSpecifications.notes(faction, filter, publishedBefore),
                CampaignPersistenceSupport.pageable(request, LATEST_PUBLISHED)), request, mapper::toDomain);
    }

    @Override
    @Transactional
    public NoteToOperatives save(final NoteToOperatives model) {
        NoteToOperatives result = mapper.toDomain(CampaignPersistenceSupport.store(HistoryOwnerType.NOTE_TO_OPERATIVE,
                model.getId(), repository,
                () -> mapper.toEntity(model), entity -> mapper.update(model, entity)));
        log.debug("Saved notetooperatives. id={}", result.getId());
        return result;
    }
}
