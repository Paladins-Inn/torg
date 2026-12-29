/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.HistoryEntryEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.HistoryEntryRepository;
import de.paladinsinn.torg.dcis.data.repository.HistoryEntrySpecifications;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * JPA implementation of the {@link HistoryPersistencePort} (ADR-053).
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean. Appending
 * joins the transaction of the caller.</p>
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaHistoryPersistenceAdapter implements HistoryPersistencePort {
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "created").and(Sort.by("id"));

    @NonNull
    private final HistoryEntryRepository repository;
    @NonNull
    private final HistoryEntryEntityMapper mapper;

    @Override
    @Transactional
    public HistoryEntry append(final HistoryEntry entry) {
        log.debug("Appending history entry. entry={}", entry);
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(entry)));
    }

    @Override
    public Optional<HistoryEntry> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<HistoryEntry> findByCreator(final HistoryOwnerType ownerType, final UUID ownerId, final UUID creator) {
        return repository.findByOwnerTypeAndOwnerIdAndCreator(ownerType, ownerId, creator).stream()
                .map(mapper::toDomain).toList();
    }

    @Override
    @Transactional
    public Set<UUID> lockProfiles(final Set<UUID> profiles) {
        Set<UUID> missing = new HashSet<>(profiles);
        repository.lockProfiles(profiles).forEach(missing::remove);
        return missing;
    }

    @Override
    @Transactional
    public boolean lockErasedOperative(final UUID operative, final Integer version) {
        return repository.lockErasedOperative(operative, version == null ? -1 : version).orElse(false);
    }

    @Override
    public boolean isFirstController(final HistoryOwnerType ownerType, final UUID ownerId, final UUID controller) {
        return repository.findFirstByOwnerTypeAndOwnerIdOrderByCreatedAscIdAsc(ownerType, ownerId)
                .filter(oldest -> controller.equals(oldest.getCreator())).isPresent()
                && repository.countSignsOfAFormerOwner(ownerType, ownerId) == 0;
    }

    @Override
    @Transactional
    public int replaceTexts(final Collection<UUID> entries, final String data, final OffsetDateTime modified) {
        return repository.replaceTexts(entries, data, modified);
    }

    @Override
    public Page<HistoryEntry> find(
            final HistoryOwnerType ownerType,
            final UUID ownerId,
            final Set<HistoryType> types,
            final UUID privateCreator,
            final boolean includeDeleted,
            final PageRequest request) {
        return page(HistoryEntrySpecifications.visible(ownerType, ownerId, types, privateCreator, includeDeleted),
                request);
    }

    @Override
    public Page<HistoryEntry> findForController(
            final HistoryOwnerType ownerType,
            final UUID ownerId,
            final Set<HistoryType> types,
            final UUID controller,
            final OffsetDateTime privateSince,
            final boolean includeDeleted,
            final PageRequest request) {
        return page(HistoryEntrySpecifications.visible(ownerType, ownerId, types, controller, privateSince,
                includeDeleted), request);
    }

    private Page<HistoryEntry> page(
            final Specification<de.paladinsinn.torg.dcis.data.model.HistoryEntry> visible, final PageRequest request) {
        var page = repository.findAll(visible,
                org.springframework.data.domain.PageRequest.of(request.page(), request.size(), NEWEST_FIRST));
        return new Page<>(page.getContent().stream().map(mapper::toDomain).toList(),
                request.page(), request.size(), page.getTotalElements());
    }
}
