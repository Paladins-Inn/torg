/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.mapper;

import de.paladinsinn.torg.codex.api.dto.CosmRefDto;
import de.paladinsinn.torg.codex.api.dto.DifficultyNumberDto;
import de.paladinsinn.torg.codex.api.dto.PublicationRefDto;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import de.paladinsinn.torg.codex.data.markup.Censor;
import de.paladinsinn.torg.codex.data.model.DifficultyNumber;
import lombok.RequiredArgsConstructor;
import org.mapstruct.Context;
import org.mapstruct.Named;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Helper component used by all MapStruct mappers (via {@code uses = TorgMappingSupport.class}).
 *
 * <p>Provides type-conversion methods that require catalog reference lookups (cosm lookup,
 * publication resolution) as well as simple value-object mappings (difficulty number).</p>
 */
@Component
@RequiredArgsConstructor
public class TorgMappingSupport {

    private final CatalogReferenceQuery catalogReferenceQuery;

    /**
     * Converts a cosm name (String) held in an entity into a {@link CosmRefDto}.
     * Falls back to {@code CosmRefDto(null, cosmName)} if the cosm cannot be found.
     */
    public CosmRefDto toCosmRef(String cosmName) {
        if (cosmName == null || cosmName.isBlank()) return null;
        return catalogReferenceQuery.findCosmByName(cosmName)
                .map(c -> new CosmRefDto(c.id(), c.name()))
                .orElse(new CosmRefDto(null, cosmName));
    }

    /**
     * Converts a set of codex-IDs (product slugs) to a list of {@link PublicationRefDto}.
     */
    public List<PublicationRefDto> toPublicationRefs(Set<String> products) {
        if (products == null || products.isEmpty()) return List.of();
        final List<PublicationRefDto> result = new ArrayList<>();
        for (final String codexId : products) {
            catalogReferenceQuery.findPublicationByCodexId(codexId)
                    .ifPresent(p -> result.add(new PublicationRefDto(p.id(), p.name())));
        }
        return Collections.unmodifiableList(result);
    }

    /** Converts a {@link DifficultyNumber} embeddable to its DTO. */
    public DifficultyNumberDto toDifficultyNumberDto(DifficultyNumber dn) {
        if (dn == null) return null;
        return new DifficultyNumberDto(dn.getLevel(), dn.getText());
    }

    /** Converts a domain-model difficulty number to its DTO. */
    public DifficultyNumberDto toDifficultyNumberDto(
            de.paladinsinn.torg.codex.domain.model.DifficultyNumber dn) {
        if (dn == null) return null;
        return new DifficultyNumberDto(dn.getLevel(), dn.getText());
    }

    /**
     * Renders a raw (un-censored) text field held by a domain model into its presentation
     * form using the request's {@link Censor}, exactly mirroring the behavior the JPA entity
     * text getters previously performed at read time. {@code null} raw values pass through
     * unchanged (see {@link Censor#apply(String)}).
     */
    @Named("censorText")
    public String censorText(String rawText, @Context Censor censor) {
        return censor.apply(rawText);
    }

    /**
     * Renders every value of a raw (un-censored) text map held by a domain model using the
     * request's {@link Censor}, preserving insertion order and keys, exactly mirroring the
     * behavior the JPA entity map getters previously performed at read time.
     */
    @Named("censorMap")
    public java.util.Map<String, String> censorMap(
            java.util.Map<String, String> rawMap, @Context Censor censor) {
        if (rawMap == null) return null;
        return rawMap.entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(
                        java.util.Map.Entry::getKey,
                        e -> censor.apply(e.getValue()),
                        (a, b) -> b,
                        java.util.LinkedHashMap::new));
    }
}
