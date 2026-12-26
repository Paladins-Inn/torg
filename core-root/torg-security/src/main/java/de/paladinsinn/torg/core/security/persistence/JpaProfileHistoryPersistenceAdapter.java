/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * JPA implementation of the {@link ProfileHistoryPersistencePort} (ADR-064): reads the history of a profile, the newest
 * event first.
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
        org.springframework.data.domain.Page<TorgUserProfileHistoryEntity> page = repository.findByProfileId(profileId,
                org.springframework.data.domain.PageRequest.of(request.page(), request.size(), NEWEST_FIRST));
        return new Page<>(page.getContent().stream().map(mapper::toDomain).toList(), request.page(), request.size(),
                page.getTotalElements());
    }
}
