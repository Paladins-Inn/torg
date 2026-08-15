/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.mapper;

import de.paladinsinn.torg.codex.api.dto.CosmRefDto;
import de.paladinsinn.torg.codex.api.dto.DifficultyNumberDto;
import de.paladinsinn.torg.codex.api.dto.PublicationRefDto;
import de.paladinsinn.torg.codex.data.model.DifficultyNumber;
import de.paladinsinn.torg.codex.data.repository.CosmRepository;
import de.paladinsinn.torg.codex.data.repository.PublicationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Helper component used by all MapStruct mappers (via {@code uses = TorgMappingSupport.class}).
 *
 * <p>Provides type-conversion methods that require repository access (cosm lookup,
 * publication resolution) as well as simple value-object mappings (difficulty number).</p>
 */
@Component
@RequiredArgsConstructor
public class TorgMappingSupport {

    private final CosmRepository cosmRepository;
    private final PublicationRepository publicationRepository;

    /**
     * Converts a cosm name (String) held in an entity into a {@link CosmRefDto}.
     * Falls back to {@code CosmRefDto(null, cosmName)} if the cosm cannot be found.
     */
    public CosmRefDto toCosmRef(String cosmName) {
        if (cosmName == null || cosmName.isBlank()) return null;
        return cosmRepository.findByNameIgnoreCase(cosmName)
                .map(c -> new CosmRefDto(c.getId(), c.getName()))
                .orElse(new CosmRefDto(null, cosmName));
    }

    /**
     * Converts a set of codex-IDs (product slugs) to a list of {@link PublicationRefDto}.
     */
    public List<PublicationRefDto> toPublicationRefs(Set<String> products) {
        if (products == null || products.isEmpty()) return List.of();
        final List<PublicationRefDto> result = new ArrayList<>();
        for (final String codexId : products) {
            publicationRepository.findByCodexId(codexId)
                    .ifPresent(p -> result.add(new PublicationRefDto(p.getId(), p.getName())));
        }
        return Collections.unmodifiableList(result);
    }

    /** Converts a {@link DifficultyNumber} embeddable to its DTO. */
    public DifficultyNumberDto toDifficultyNumberDto(DifficultyNumber dn) {
        if (dn == null) return null;
        return new DifficultyNumberDto(dn.getLevel(), dn.getText());
    }
}

