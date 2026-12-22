/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.NoteToOperativesPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.NoteToOperativesEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.CampaignSpecifications;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link NoteToOperativesPersistencePort}: the notes to operatives.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
public class JpaNoteToOperativesPersistenceAdapter implements NoteToOperativesPersistencePort {
    private static final Sort LATEST_PUBLISHED =
            Sort.by(Sort.Direction.DESC, "publishDate").and(Sort.by("name")).and(Sort.by("id"));

    private final NoteToOperativesRepository repository;
    private final NoteToOperativesEntityMapper mapper;
    private final HistoryPersistencePort history;

    /**
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     * @param history    the persistence of the history entries; joins the transaction of the change.
     */
    public JpaNoteToOperativesPersistenceAdapter(
            final NoteToOperativesRepository repository,
            final NoteToOperativesEntityMapper mapper,
            final HistoryPersistencePort history) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.history = Objects.requireNonNull(history, "history");
    }

    @Override
    public Optional<NoteToOperatives> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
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
    public NoteToOperatives save(final NoteToOperatives model, final HistoryEntry entry) {
        // One transaction: the object and the entry of its change are stored together or not at all (ADR-053).
        NoteToOperatives result = mapper.toDomain(CampaignPersistenceSupport.store(model.getId(), repository,
                () -> mapper.toEntity(model), entity -> mapper.update(model, entity)));
        log.debug("Saved notetooperatives. id={}", result.getId());
        history.append(entry);
        return result;
    }
}
