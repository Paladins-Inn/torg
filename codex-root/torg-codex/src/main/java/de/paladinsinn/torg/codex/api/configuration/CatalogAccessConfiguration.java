/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.deck.DeckAccessPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The stateless access policies of the catalog as beans, so that the catalog wiring and the tests take them as
 * collaborators instead of creating them.
 */
@Configuration
public class CatalogAccessConfiguration {

    /**
     * @return the reader access policy shared by all catalog queries and the editorial draft preview (ADR-019).
     */
    @Bean
    CatalogAccessPolicy catalogAccessPolicy() {
        return new CatalogAccessPolicy();
    }

    /**
     * @return the access policy of the card decks.
     */
    @Bean
    DeckAccessPolicy deckAccessPolicy() {
        return new DeckAccessPolicy();
    }
}
