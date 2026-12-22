/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.data.mapper.UserProfileEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.UserProfileRepository;
import de.paladinsinn.torg.dcis.data.repository.UserProfileSpecifications;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link UserProfilePersistencePort} (ADR-056).
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
public class JpaUserProfilePersistenceAdapter implements UserProfilePersistencePort {
    private static final Sort BY_NAME = Sort.by(Sort.Order.asc("name").ignoreCase(), Sort.Order.asc("id"));

    private final UserProfileRepository repository;
    private final UserProfileEntityMapper mapper;
    private final HistoryPersistencePort history;

    /**
     * @param repository the Spring Data repository of the profiles.
     * @param mapper     the entity mapper.
     * @param history    the persistence of the history entries; joins the transaction of the change.
     */
    public JpaUserProfilePersistenceAdapter(
            final UserProfileRepository repository,
            final UserProfileEntityMapper mapper,
            final HistoryPersistencePort history) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.history = Objects.requireNonNull(history, "history");
    }

    @Override
    public Optional<UserProfile> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<UserProfile> findByIdentity(final String issuer, final String subject) {
        return repository.findByIssuerAndSubject(issuer, subject).map(mapper::toDomain);
    }

    @Override
    public Optional<UserProfile> findByUserName(final String userName) {
        return repository.findByUserName(userName).map(mapper::toDomain);
    }

    @Override
    public List<UserProfile> findAllById(final Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return repository.findAll((root, query, builder) -> root.get("id").in(ids), BY_NAME).stream()
                .map(mapper::toDomain).toList();
    }

    @Override
    public Page<UserProfile> find(final UserProfileSearch search, final PageRequest request) {
        org.springframework.data.domain.Page<de.paladinsinn.torg.dcis.data.model.UserProfile> page =
                repository.findAll(UserProfileSpecifications.matching(search),
                        org.springframework.data.domain.PageRequest.of(request.page(), request.size(), BY_NAME));
        return new Page<>(page.getContent().stream().map(mapper::toDomain).toList(),
                request.page(), request.size(), page.getTotalElements());
    }

    @Override
    public List<UserProfile> findAll(final UserProfileSearch search) {
        return repository.findAll(UserProfileSpecifications.matching(search), BY_NAME).stream()
                .map(mapper::toDomain).toList();
    }

    @Override
    @Transactional
    public UserProfile save(final UserProfile profile, final HistoryEntry entry) {
        // One transaction: the profile and the entry of its change are stored together or not at all (ADR-053).
        Optional<de.paladinsinn.torg.dcis.data.model.UserProfile> existing = repository.findById(profile.getId());

        de.paladinsinn.torg.dcis.data.model.UserProfile entity;
        if (existing.isPresent()) {
            entity = existing.get();
            mapper.update(profile, entity);
            log.debug("Updating user profile. id={}", entity.getId());
        } else {
            entity = mapper.toEntity(profile);
            log.debug("Creating user profile. id={}", entity.getId());
        }

        UserProfile result = mapper.toDomain(repository.saveAndFlush(entity));
        history.append(entry);
        return result;
    }
}
