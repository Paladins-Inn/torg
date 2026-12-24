/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.ApiKeyEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.ApiKeyRepository;
import de.paladinsinn.torg.dcis.domain.model.ApiKey;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link ApiKeyPersistencePort} (ADR-061).
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaApiKeyPersistenceAdapter implements ApiKeyPersistencePort {
    @NonNull
    private final ApiKeyRepository repository;
    @NonNull
    private final ApiKeyEntityMapper mapper;
    @NonNull
    private final HistoryPersistencePort history;

    @Override
    public List<ApiKey> findByOwner(final UUID profileId) {
        return repository.findByOwnerProfileIdOrderByCreatedDescIdAsc(profileId).stream().map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<ApiKey> findByPrefix(final String prefix) {
        return repository.findByPrefix(prefix).stream().map(mapper::toDomain).toList();
    }

    @Override
    public Optional<ApiKey> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    @Transactional
    public ApiKey create(final ApiKey key, final HistoryEntry entry) {
        // One transaction: the key and the entry of its creation are stored together or not at all (ADR-053).
        ApiKey result = mapper.toDomain(repository.saveAndFlush(mapper.toEntity(key)));
        history.append(entry);
        log.debug("Created API key. id={}, profile={}", result.getId(), result.getOwnerProfileId());
        return result;
    }

    @Override
    @Transactional
    public Optional<ApiKey> update(final ApiKey key, final HistoryEntry entry) {
        // One transaction: the change and its entry are stored together or not at all (ADR-053).
        Optional<de.paladinsinn.torg.dcis.data.model.ApiKey> existing = repository.findById(key.getId());
        if (existing.isEmpty()) {
            log.debug("API key not changed: it no longer exists. id={}", key.getId());
            return Optional.empty();
        }
        de.paladinsinn.torg.dcis.data.model.ApiKey entity = existing.get();
        mapper.update(key, entity);
        ApiKey result = mapper.toDomain(repository.saveAndFlush(entity));
        history.append(entry);
        log.debug("Changed API key. id={}, profile={}", result.getId(), result.getOwnerProfileId());
        return Optional.of(result);
    }

    @Override
    @Transactional
    public void delete(final ApiKey key, final HistoryEntry entry) {
        repository.deleteById(key.getId());
        repository.flush();
        history.append(entry);
        log.debug("Deleted API key. id={}, profile={}", key.getId(), key.getOwnerProfileId());
    }

    @Override
    @Transactional
    public void recordUse(final UUID id, final OffsetDateTime lastUsed) {
        int changed = repository.recordUse(id, lastUsed);
        log.trace("Recorded the use of an API key. id={}, changed={}", id, changed);
    }
}
