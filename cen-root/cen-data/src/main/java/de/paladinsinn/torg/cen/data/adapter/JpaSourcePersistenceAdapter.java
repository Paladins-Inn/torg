/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.adapter;

import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.data.mapper.SourceEntityMapper;
import de.paladinsinn.torg.cen.data.model.SourceEntity;
import de.paladinsinn.torg.cen.data.model.SourceKey;
import de.paladinsinn.torg.cen.data.repository.CenSourceRepository;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA adapter of the source copies (ADR-065).
 */
@Transactional(readOnly = true)
public class JpaSourcePersistenceAdapter implements SourcePersistencePort {
    private final CenSourceRepository repository;
    private final SourceEntityMapper mapper;

    /**
     * @param repository the repository.
     * @param mapper     the mapper.
     */
    public JpaSourcePersistenceAdapter(final CenSourceRepository repository, final SourceEntityMapper mapper) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    @Override
    public Optional<SourceRecord> find(final SourceRef ref) {
        return repository.findById(key(ref)).map(this::record);
    }

    @Override
    @Transactional
    public Optional<SourceRecord> lock(final SourceRef ref) {
        return repository.lockByKey(key(ref)).map(this::record);
    }

    private SourceRecord record(final SourceEntity entity) {
        return new SourceRecord(mapper.toDomain(entity), entity.getReceived(), entity.getConsentEnded());
    }

    @Override
    @Transactional
    public void save(final SourceRecord record) {
        SourceKey key = key(record.source().ref());
        SourceEntity entity = repository.findById(key).orElseGet(() -> {
            SourceEntity created = new SourceEntity();
            created.setKey(key);
            return created;
        });
        mapper.update(record.source(), entity);
        entity.setReceived(record.received());
        entity.setConsentEnded(record.consentEnded());
        repository.save(entity);
    }

    @Override
    public List<SourceObject> findAll(final Collection<SourceRef> refs) {
        if (refs.isEmpty()) {
            return List.of();
        }
        return repository.findByKeyIn(refs.stream().map(JpaSourcePersistenceAdapter::key).toList()).stream()
                .map(mapper::toDomain).toList();
    }

    @Override
    @Transactional
    public List<SourceObject> lockAll(final Collection<SourceRef> refs) {
        if (refs.isEmpty()) {
            return List.of();
        }
        return repository.lockByKeyIn(refs.stream().map(JpaSourcePersistenceAdapter::key).toList()).stream()
                .map(mapper::toDomain).toList();
    }

    @Override
    public List<SourceObject> search(final String text, final Collection<String> factions, final Instant now,
                                     final int limit) {
        return repository.searchLinkable(text.toLowerCase(Locale.ROOT), factions, now, PageRequest.of(0, limit))
                .stream()
                .map(mapper::toDomain).toList();
    }

    @Override
    @Transactional
    public int deleteWithoutArticlesReceivedBefore(final Instant before) {
        return repository.deleteWithoutArticlesReceivedBefore(before);
    }

    @Override
    public List<SourceRecord> findByParent(final UUID parent) {
        return repository.findByParentId(parent).stream().map(this::record).toList();
    }

    @Override
    @Transactional
    public void forgetTeamMember(final UUID operative) {
        repository.deleteTeamMember(operative);
    }

    private static SourceKey key(final SourceRef ref) {
        return new SourceKey(ref.kind().name(), ref.id());
    }
}
