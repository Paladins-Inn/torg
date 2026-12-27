/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the accessible name of game tokens (A11Y-24, WCAG 1.1.1): the token is an image with the name of the token as
 * {@code aria-label}, and the sanitizer of the pipeline keeps exactly these attributes on {@code span}.
 */
class GameTokenAccessibleNameTest {
    private final ConditionalBlockProcessor conditionalProcessor = new ConditionalBlockProcessor();
    private final EntityReferenceProcessor entityProcessor = new EntityReferenceProcessor();
    private final RawHtmlProcessor rawHtmlProcessor = new RawHtmlProcessor();
    private final GameTokenProcessor gameTokenProcessor = new GameTokenProcessor();
    private final MarkdownProcessor markdownProcessor = new MarkdownProcessor();

    private final TorgMarkupService service = new TorgMarkupService(conditionalProcessor, entityProcessor,
            rawHtmlProcessor,
            new EntityBlockProcessor((area, slug) -> Optional.empty(), conditionalProcessor, entityProcessor,
                    rawHtmlProcessor, gameTokenProcessor, markdownProcessor),
            gameTokenProcessor, markdownProcessor);

    @Test
    void theProcessorRendersATokenAsImageWithItsNameAsAccessibleName() {
        assertThat(gameTokenProcessor.process("Take [shock]"))
                .isEqualTo("Take <span class=\"game-token game-token-shock\" role=\"img\" aria-label=\"Shock\""
                        + " title=\"Shock\"></span>");
    }

    @Test
    void theRenderedTokenKeepsRoleAriaLabelAndTitleAfterTheSanitizer() {
        assertThat(service.render("Take [wound] and [possibilities]", Set.of()))
                .contains("<span class=\"game-token game-token-wound\" role=\"img\" aria-label=\"Wound\""
                                + " title=\"Wound\"></span>",
                        "<span class=\"game-token game-token-possibilities\" role=\"img\""
                                + " aria-label=\"Possibilities\" title=\"Possibilities\"></span>");
    }

    @Test
    void tokensWithoutAnIconAndUnknownTokensGetTheSameAccessibleName() {
        String html = service.render("[RELOAD] [shotgun] [small] [DAZING] [FATIGUES] [HEAD] [dragon]", Set.of());

        assertThat(html).contains(
                "game-token-reload\" role=\"img\" aria-label=\"Reload\"",
                "game-token-shotgun\" role=\"img\" aria-label=\"Shotgun\"",
                "game-token-small\" role=\"img\" aria-label=\"Small\"",
                "game-token-dazing\" role=\"img\" aria-label=\"Dazing\"",
                "game-token-fatigues\" role=\"img\" aria-label=\"Fatigues\"",
                "game-token-head\" role=\"img\" aria-label=\"Head\"",
                "game-token-unknown\" role=\"img\" aria-label=\"Dragon\"");
    }

    @Test
    void theSanitizerAllowsOnlyTheRoleImgOnSpan() {
        String html = service.render("[HTML:<span role=\"button\" aria-label=\"Click\">x</span>]"
                + " [HTML:<span role=\"img presentation\">y</span>]", Set.of());

        assertThat(html).doesNotContain("role=").contains("aria-label=\"Click\"");
    }

    @Test
    void theSanitizerDropsRoleAndAriaLabelOnOtherElements() {
        String html = service.render("[HTML:<a href=\"/x\" role=\"img\" aria-label=\"Link\">x</a>]"
                + " [HTML:<img class=\"icon\" src=\"/static/icons/x.svg\" role=\"img\" aria-label=\"Icon\" alt=\"\">]",
                Set.of());

        assertThat(html).doesNotContain("role=", "aria-label=").contains("href=\"/x\"");
    }

    @Test
    void theSanitizerKeepsAnEmptyAltTextOfADecorativeImage() {
        String html = service.render("[HTML:<img class=\"icon\" src=\"/static/icons/move_fly.svg\" alt=\"\">]",
                Set.of());

        assertThat(html).contains("<img class=\"icon\" src=\"/static/icons/move_fly.svg\" alt=\"\"");
    }
}
