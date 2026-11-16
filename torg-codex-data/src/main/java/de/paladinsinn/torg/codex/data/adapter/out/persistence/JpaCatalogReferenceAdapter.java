/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.in.CatalogReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import de.paladinsinn.torg.codex.application.port.out.CatalogEntryReference;
import de.paladinsinn.torg.codex.application.port.out.CatalogReferencePersistencePort;
import de.paladinsinn.torg.codex.data.mapper.CatalogReferenceEntityMapper;
import de.paladinsinn.torg.codex.data.model.Publication;
import de.paladinsinn.torg.codex.data.repository.CosmRepository;
import de.paladinsinn.torg.codex.data.repository.PublicationRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Secondary adapter that resolves references through Spring Data JPA repositories.
 */
public final class JpaCatalogReferenceAdapter implements CatalogReferencePersistencePort {

    private final CosmRepository cosmRepository;
    private final PublicationRepository publicationRepository;
    private final CatalogReferenceEntityMapper mapper;

    public JpaCatalogReferenceAdapter(
            CosmRepository cosmRepository,
            PublicationRepository publicationRepository,
            CatalogReferenceEntityMapper mapper) {
        this.cosmRepository = cosmRepository;
        this.publicationRepository = publicationRepository;
        this.mapper = mapper;
    }

    @Override
    public Optional<CatalogEntryReference> findCosmBySlug(String slug) {
        return cosmRepository.findBySlug(slug).map(mapper::toCosmReference);
    }

    @Override
    public Optional<CatalogReference> findPublicationByCodexId(String codexId) {
        return publicationRepository.findByCodexId(codexId).map(this::toReference);
    }

    @Override
    public List<CatalogPublicationReference> findPublicationsByProductId(int productId) {
        return publicationRepository.findByProductId(productId).stream()
                .map(this::toPublicationReference)
                .toList();
    }

    @Override
    public List<CatalogPublicationReference> findPublicationsByProductIds(Set<Integer> productIds) {
        return productIds.isEmpty() ? List.of() : publicationRepository.findReferencesByProductIds(productIds);
    }

    private CatalogReference toReference(Publication publication) {
        return new CatalogReference(publication.getId(), publication.getName());
    }

    private CatalogPublicationReference toPublicationReference(Publication publication) {
        return new CatalogPublicationReference(
                publication.getId(), publication.getName(), publication.getCodexId());
    }
}
