/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationResources;
import de.paladinsinn.torg.codex.data.repository.EditorialPublicationResourceRepository;
import de.paladinsinn.torg.codex.data.repository.PublicationRepository;
import de.paladinsinn.torg.codex.data.model.EditorialPublicationResource;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Persists the mapping of publications to their Keycloak resources; never grants, roles or credentials.
 *
 * <p>A {@code @Component}, not a {@code @Repository}: Spring's persistence exception translation would turn the
 * {@link IllegalArgumentException} and {@link IllegalStateException} of {@link #register(UUID, String)} into an
 * {@code InvalidDataAccessApiUsageException}, and the caller, which handles the exceptions of the port, would miss
 * them. The Spring Data repositories behind it still translate database errors.
 */
@Component
@RequiredArgsConstructor
public class JpaEditorialPublicationResourceAdapter implements EditorialPublicationResources {
    private final EditorialPublicationResourceRepository resources;
    private final PublicationRepository publications;

    @Override
    @Transactional(readOnly = true)
    public Map<String, String> registered(Set<String> codexIds) {
        if (codexIds.isEmpty()) {
            return Map.of();
        }
        return resources.registered(codexIds).stream().collect(Collectors.toUnmodifiableMap(
                EditorialPublicationResourceRepository.Mapping::getCodexId,
                EditorialPublicationResourceRepository.Mapping::getResourceId));
    }

    @Override
    @Transactional
    public void register(UUID publicationId, String resourceId) {
        if (resourceId == null || resourceId.isBlank() || resourceId.contains("#")) {
            throw new IllegalArgumentException("Invalid resource identifier");
        }
        var existing = resources.findById(publicationId);
        if (existing.isEmpty()) {
            resources.save(new EditorialPublicationResource(publications.getReferenceById(publicationId), resourceId));
        } else if (!existing.get().getResourceId().equals(resourceId)) {
            throw new IllegalStateException("Publication already registered with a different resource");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> resourceOf(UUID publicationId) {
        return resources.findById(publicationId).map(EditorialPublicationResource::getResourceId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> unregistered() {
        return resources.unregistered().stream().collect(Collectors.toUnmodifiableMap(
                EditorialPublicationResourceRepository.Publication::getId,
                EditorialPublicationResourceRepository.Publication::getCodexId));
    }
}
