/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.api.mapper;

import de.paladinsinn.torg.codex.api.dto.DifficultyNumberDto;
import de.paladinsinn.torg.codex.api.dto.PublicationRefDto;
import de.paladinsinn.torg.codex.application.port.in.CatalogReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import de.paladinsinn.torg.codex.domain.model.DifficultyNumber;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.markup.TorgMarkupService;
import org.junit.jupiter.api.Test;

import java.util.AbstractMap;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Fallbacks of the shared MapStruct helper (ADR-014): missing and blank values map to {@code null} or empty
 * collections, unknown references keep their slug, and censored maps keep their keys and order.
 */
class TorgMappingSupportFallbackTest {

    private static final CatalogReference CORE_RULES = new CatalogReference(
            UUID.fromString("00000000-0000-0000-0000-000000000c0e"), "Core Rules");

    private final CatalogReferenceQuery references = mock(CatalogReferenceQuery.class);
    private final TorgMappingSupport support = new TorgMappingSupport(references);

    @Test
    void cosmSetWithoutUsableSlugsHasNoCosm() {
        assertThat(support.toCosmRef(null)).isNull();
        assertThat(support.toCosmRef(new HashSet<>(Arrays.asList(null, " ")))).isNull();
    }

    @Test
    void foldedSlugsSkipMissingAndBlankValues() {
        assertThat(support.foldSlugs(new HashSet<>(Arrays.asList(null, "  ", "miracles")))).isEqualTo("miracles");
        assertThat(support.foldSlugs(new HashSet<>(Arrays.asList(null, "  ")))).isNull();
    }

    @Test
    void publicationReferencesContainOnlyResolvedPublications() {
        when(references.findPublicationByCodexId("core-rulebook")).thenReturn(Optional.of(CORE_RULES));
        when(references.findPublicationByCodexId("unknown")).thenReturn(Optional.empty());

        assertThat(support.toPublicationRefs(null)).isEmpty();
        assertThat(support.toPublicationRefs(Set.of())).isEmpty();
        assertThat(support.toPublicationRefs(Set.of("core-rulebook", "unknown")))
                .containsExactly(new PublicationRefDto(CORE_RULES.id(), "Core Rules"));
    }

    @Test
    void requiredProductsOfAnEmptySetAreEmpty() {
        assertThat(support.toRequiredProducts(Set.of())).isEmpty();
    }

    @Test
    void difficultyNumberMapsLevelAndTextAndPassesAMissingValueThrough() {
        assertThat(support.toDifficultyNumberDto(new DifficultyNumber("Hard", "+4")))
                .isEqualTo(new DifficultyNumberDto("Hard", "+4"));
        assertThat(support.toDifficultyNumberDto(null)).isNull();
    }

    @Test
    void censoredMapKeepsKeysAndOrderAndPassesAMissingMapThrough() {
        Censor censor = upperCaseCensor();
        Map<String, String> raw = new LinkedHashMap<>();
        raw.put("b", "second");
        raw.put("a", "first");

        assertThat(support.censorMap(raw, censor)).containsExactly(Map.entry("b", "SECOND"), Map.entry("a", "FIRST"));
        assertThat(support.censorMap(null, censor)).isNull();
    }

    @Test
    void censoredMapKeepsTheLastValueOfADuplicateKey() {
        Map<String, String> duplicates = new AbstractMap<>() {
            @Override
            public Set<Entry<String, String>> entrySet() {
                return new java.util.LinkedHashSet<>(List.of(
                        new SimpleImmutableEntry<>("k", "first"),
                        new SimpleImmutableEntry<>("k", "last")));
            }
        };

        assertThat(support.censorMap(duplicates, upperCaseCensor())).containsExactly(Map.entry("k", "LAST"));
    }

    private static Censor upperCaseCensor() {
        TorgMarkupService markup = mock(TorgMarkupService.class);
        when(markup.render(anyString(), eq(Set.of()))).thenAnswer(call -> call.<String>getArgument(0).toUpperCase());
        return Censor.unauthenticated(markup);
    }
}
