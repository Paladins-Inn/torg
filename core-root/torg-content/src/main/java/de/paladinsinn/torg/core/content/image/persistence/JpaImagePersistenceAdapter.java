/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.persistence;

import de.paladinsinn.torg.core.application.image.ImagePersistencePort;
import de.paladinsinn.torg.core.domain.image.Image;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Driven adapter storing images through JPA. */
@Transactional
@RequiredArgsConstructor
public class JpaImagePersistenceAdapter implements ImagePersistencePort {
    private final ImageEntityRepository repository;
    private final ImageEntityMapper mapper;

    @Override
    public Image save(Image image) {
        return mapper.toDomain(repository.save(mapper.toEntity(image)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Image> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Image> findDetails(UUID id) {
        return repository.findDetailsById(id).map(mapper::fromDetails).map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Image> findAllDetails(final Collection<UUID> ids) {
        return ids.isEmpty() ? List.of() : repository.findDetailsByIdIn(ids).stream().map(mapper::fromDetails)
                .map(mapper::toDomain).toList();
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }

    @Override
    public int replaceOwner(final String owner, final String replacement) {
        return repository.replaceOwner(owner, replacement);
    }
}
