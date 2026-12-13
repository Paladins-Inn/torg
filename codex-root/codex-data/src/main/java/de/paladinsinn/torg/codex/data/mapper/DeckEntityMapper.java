/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * MapStruct mapper between the {@code Deck}/{@code DeckCardEmbeddable} JPA entities and the
 * framework-independent {@code Deck}/{@code DeckCard} domain records (ADR-032).
 *
 * <p>{@code deckType} maps by enum name: the import script writes
 * {@code COSM|DRAMA|DESTINY|MAGIC_ITEM|CYBERWARE|PROGRAM|INJURY} directly, matching
 * {@code DeckType}'s constant names exactly.
 */
@Mapper(componentModel = "spring")
public interface DeckEntityMapper {

    @Mapping(target = "type", source = "deckType")
    de.paladinsinn.torg.codex.domain.deck.Deck toDomain(de.paladinsinn.torg.codex.data.model.Deck entity);

    @Mapping(target = "code", source = "cardCode")
    @Mapping(target = "order", source = "cardOrder")
    de.paladinsinn.torg.codex.domain.deck.DeckCard toDomain(de.paladinsinn.torg.codex.data.model.DeckCardEmbeddable embeddable);
}
