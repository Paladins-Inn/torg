/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that {@link Censor} renders gated markup differently depending on the owned products it was
 * created with, and that it is insulated from later changes to the caller's product set.
 */
class CensorTest {

    private static final String GATED = "Open lore. <IF:aysle-sourcebook>Secret of the Gaunt Man.</IF>"
            + "<IF:!aysle-sourcebook>Buy the Aysle sourcebook.</IF>";

    private final TorgMarkupService markupService = markupService();

    private static TorgMarkupService markupService() {
        ConditionalBlockProcessor conditional = new ConditionalBlockProcessor();
        EntityReferenceProcessor entities = new EntityReferenceProcessor();
        RawHtmlProcessor rawHtml = new RawHtmlProcessor();
        GameTokenProcessor tokens = new GameTokenProcessor();
        MarkdownProcessor markdown = new MarkdownProcessor();
        return new TorgMarkupService(conditional, entities, rawHtml,
                new EntityBlockProcessor((area, slug) -> Optional.empty(), conditional, entities, rawHtml, tokens, markdown),
                tokens, markdown);
    }

    @Test
    void ownerSeesGatedContentWhileAnonymousReaderSeesTheTeaser() {
        String owner = Censor.of(markupService, Set.of("aysle-sourcebook")).apply(GATED);
        String anonymous = Censor.unauthenticated(markupService).apply(GATED);

        assertThat(owner).contains("Open lore.").contains("Secret of the Gaunt Man.")
                .doesNotContain("Buy the Aysle sourcebook.");
        assertThat(anonymous).contains("Open lore.").contains("Buy the Aysle sourcebook.")
                .doesNotContain("Secret of the Gaunt Man.");
        assertThat(owner).isNotEqualTo(anonymous);
    }

    @Test
    void ownershipOfAnUnrelatedProductBehavesLikeAnonymous() {
        String unrelated = Censor.of(markupService, Set.of("core-rulebook")).apply(GATED);

        assertThat(unrelated).isEqualTo(Censor.unauthenticated(markupService).apply(GATED));
    }

    @Test
    void ownedProductsAreCopiedAtCreation() {
        Set<String> owned = new HashSet<>(Set.of("aysle-sourcebook"));
        Censor censor = Censor.of(markupService, owned);
        owned.clear();

        assertThat(censor.apply(GATED)).contains("Secret of the Gaunt Man.");
    }

    @Test
    void nullTextStaysNull() {
        assertThat(Censor.unauthenticated(markupService).apply(null)).isNull();
        assertThat(Censor.of(markupService, Set.of("aysle-sourcebook")).apply(null)).isNull();
    }
}
