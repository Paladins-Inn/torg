/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPseudonymization;
import de.paladinsinn.torg.dcis.data.mapper.HistoryEntryEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.HistoryEntryRepository;
import de.paladinsinn.torg.dcis.data.repository.HistoryEntrySpecifications;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * JPA implementation of the {@link HistoryPersistencePort} (ADR-053).
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean. Appending
 * joins the transaction of the change it records.</p>
 */
@Slf4j
public class JpaHistoryPersistenceAdapter implements HistoryPersistencePort {
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "created").and(Sort.by("id"));

    private final HistoryEntryRepository repository;
    private final HistoryEntryEntityMapper mapper;

    /**
     * @param repository the Spring Data repository.
     * @param mapper     the entity mapper.
     */
    public JpaHistoryPersistenceAdapter(final HistoryEntryRepository repository, final HistoryEntryEntityMapper mapper) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    @Override
    @Transactional
    public HistoryEntry append(final HistoryEntry entry) {
        log.debug("Appending history entry. entry={}", entry);
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(entry)));
    }

    @Override
    @Transactional
    public int pseudonymize(final HistoryPseudonymization pseudonymization) {
        int count = repository.pseudonymize(pseudonymization.ownerType(), pseudonymization.ownerId(),
                pseudonymization.formerCreator(), pseudonymization.creator(), pseudonymization.data(),
                pseudonymization.modified());
        log.debug("Pseudonymized history entries. owner={}, count={}", pseudonymization.ownerId(), count);
        return count;
    }

    @Override
    public Page<HistoryEntry> find(
            final HistoryOwnerType ownerType,
            final UUID ownerId,
            final Set<HistoryType> types,
            final String privateCreator,
            final boolean includeDeleted,
            final PageRequest request) {
        var page = repository.findAll(
                HistoryEntrySpecifications.visible(ownerType, ownerId, types, privateCreator, includeDeleted),
                org.springframework.data.domain.PageRequest.of(request.page(), request.size(), NEWEST_FIRST));
        return new Page<>(page.getContent().stream().map(mapper::toDomain).toList(),
                request.page(), request.size(), page.getTotalElements());
    }
}
