/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * JPA implementation of the {@link ProfileHistoryPersistencePort} (ADR-053, ADR-064): reads the history of a profile
 * with the visibilities of the reader, the newest event first, and stores manual entries.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaProfileHistoryPersistenceAdapter implements ProfileHistoryPersistencePort {
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("created"), Sort.Order.desc("id"));

    @NonNull
    private final TorgUserProfileHistoryRepository repository;
    @NonNull
    private final ProfileHistoryEntityMapper mapper;

    @Override
    public Page<ProfileHistoryEvent> findByProfile(final UUID profileId, final PageRequest request) {
        return toPage(repository.findByProfileId(profileId, pageable(request)), request);
    }

    @Override
    public Page<ProfileHistoryEvent> findByProfile(final UUID profileId, final Set<HistoryVisibility> visible,
                                                   final UUID privateCreator, final PageRequest request) {
        List<HistoryVisibility> levels = List.copyOf(visible);
        if (privateCreator != null) {
            // An empty IN list is not portable: only the own private entries count then.
            return toPage(levels.isEmpty()
                    ? repository.findByProfileIdAndVisibilityAndCreatorProfileId(profileId,
                    HistoryVisibility.PRIVATE, privateCreator, pageable(request))
                    : repository.findVisibleOrCreatedBy(profileId, levels, privateCreator, pageable(request)), request);
        }
        if (visible.isEmpty()) {
            return new Page<>(List.of(), request.page(), request.size(), 0);
        }
        if (visible.containsAll(EnumSet.allOf(HistoryVisibility.class))) {
            return findByProfile(profileId, request);
        }
        return toPage(repository.findByProfileIdAndVisibilityIn(profileId, levels, pageable(request)), request);
    }

    @Override
    public Optional<ProfileHistoryEvent> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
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
    public ProfileHistoryEvent append(final ProfileHistoryEvent event) {
        return mapper.toDomain(repository.saveAndFlush(mapper.toEntity(event)));
    }

    private static org.springframework.data.domain.PageRequest pageable(final PageRequest request) {
        return org.springframework.data.domain.PageRequest.of(request.page(), request.size(), NEWEST_FIRST);
    }

    private Page<ProfileHistoryEvent> toPage(
            final org.springframework.data.domain.Page<TorgUserProfileHistoryEntity> page, final PageRequest request) {
        return new Page<>(page.getContent().stream().map(mapper::toDomain).toList(), request.page(), request.size(),
                page.getTotalElements());
    }
}
