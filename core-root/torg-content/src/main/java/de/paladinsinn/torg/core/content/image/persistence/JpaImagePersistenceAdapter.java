/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.persistence;

import de.paladinsinn.torg.core.application.image.ImagePersistencePort;
import de.paladinsinn.torg.core.domain.image.Image;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/** Driven adapter storing images through JPA. */
@Transactional
public class JpaImagePersistenceAdapter implements ImagePersistencePort {
    private final ImageEntityRepository repository;
    private final ImageEntityMapper mapper;

    public JpaImagePersistenceAdapter(ImageEntityRepository repository, ImageEntityMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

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
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }
}
