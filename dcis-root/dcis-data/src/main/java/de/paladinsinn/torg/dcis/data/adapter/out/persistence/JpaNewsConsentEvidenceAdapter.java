/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceFilter;
import de.paladinsinn.torg.dcis.application.port.out.NewsConsentEvidencePersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.NewsConsentEvidenceEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.NewsConsentEvidenceRepository;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence;
import jakarta.persistence.criteria.Predicate;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * JPA implementation of the {@link NewsConsentEvidencePersistencePort} (ADR-041). The changes are single statements
 * with their condition, so a hold and the deletion after the retention cannot overtake each other.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 *
 * @author klenkes74
 * @since 4.2.0
 */
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaNewsConsentEvidenceAdapter implements NewsConsentEvidencePersistencePort {
    private static final Sort LATEST_FIRST = Sort.by(Sort.Direction.DESC, "granted").and(Sort.by("id"));

    @NonNull
    private final NewsConsentEvidenceRepository repository;
    @NonNull
    private final NewsConsentEvidenceEntityMapper mapper;

    @Override
    @Transactional
    public boolean lockOpenProfile(final UUID profile) {
        return repository.lockProfile(profile).orElse(false);
    }

    @Override
    @Transactional
    public void add(final NewsConsentEvidence evidence) {
        repository.saveAndFlush(mapper.toEntity(evidence));
    }

    @Override
    @Transactional
    public int end(final UUID operative, final OffsetDateTime ended) {
        return repository.end(operative, ended);
    }

    @Override
    public Page<NewsConsentEvidence> find(final NewsConsentEvidenceFilter filter, final PageRequest request) {
        var page = repository.findAll(matching(filter),
                org.springframework.data.domain.PageRequest.of(request.page(), request.size(), LATEST_FIRST));
        return new Page<>(page.getContent().stream().map(mapper::toDomain).toList(), request.page(), request.size(),
                page.getTotalElements());
    }

    private static Specification<de.paladinsinn.torg.dcis.data.model.NewsConsentEvidence> matching(
            final NewsConsentEvidenceFilter filter) {
        return (root, query, builder) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (filter.operative() != null) {
                conditions.add(builder.equal(root.get("operative"), filter.operative()));
            }
            if (filter.profile() != null) {
                conditions.add(builder.equal(root.get("profile"), filter.profile()));
            }
            return builder.and(conditions.toArray(Predicate[]::new));
        };
    }

    @Override
    @Transactional
    public boolean setHold(final UUID id, final OffsetDateTime held) {
        return (held == null ? repository.release(id) : repository.hold(id, held)) > 0;
    }

    @Override
    public boolean exists(final UUID id) {
        return repository.existsById(id);
    }

    @Override
    @Transactional
    public int startRetention(final UUID profile, final OffsetDateTime deleted, final OffsetDateTime deleteAfter) {
        return repository.startRetention(profile, deleted, deleteAfter);
    }

    @Override
    public List<UUID> findDue(final OffsetDateTime now) {
        return repository.findDue(now);
    }

    @Override
    @Transactional
    public boolean deleteDue(final UUID id, final OffsetDateTime now) {
        return repository.deleteDue(id, now) > 0;
    }
}
