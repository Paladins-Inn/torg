/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.deck;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins {@link DeckArchiveLayout} against the literal path allow-list
 * {@code GatedResourceController} enforces (ADR-031), so a regression here is caught before it
 * would otherwise surface as a silent 404 in production.
 */
class DeckArchiveLayoutTest {

    // Mirrors GatedResourceController.SLUG_PATTERN / RELATIVE_PATH_PATTERN exactly.
    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9-]+$");
    private static final Pattern RELATIVE_PATH_PATTERN = Pattern.compile("^(?:/[a-z0-9][a-z0-9_-]*+)++\\.webp$");

    @ParameterizedTest
    @ValueSource(strings = {"IE-AY01", "01-A", "01", "IE-AK01"})
    void gatedUrlForEveryCardCodeFamilyMatchesTheGatedResourceControllersOwnAllowList(final String code) {
        DeckCard card = new DeckCard(code, "infiniverse-jay-rutley-booster-aysle", 1);
        String fileName = DeckArchiveLayout.cardAssetFileName(card, "webp");
        String url = DeckArchiveLayout.gatedUrl(card.publicationCodexId(), "aysle-cosm", fileName);

        assertThat(SLUG_PATTERN.matcher(card.publicationCodexId()).matches()).isTrue();
        String relativePath = url.substring(("/gated/" + card.publicationCodexId()).length());
        assertThat(RELATIVE_PATH_PATTERN.matcher(relativePath).matches())
                .as("relative path %s for code %s", relativePath, code)
                .isTrue();
    }

    @Test
    void backAssetUrlAlsoMatchesTheAllowList() {
        String fileName = DeckArchiveLayout.backAssetFileName("webp");
        String url = DeckArchiveLayout.gatedUrl("deck-core", "aysle-cosm", fileName);
        String relativePath = url.substring("/gated/deck-core".length());
        assertThat(RELATIVE_PATH_PATTERN.matcher(relativePath).matches()).isTrue();
    }

    @Test
    void classpathAssetPathHasNoLeadingSlashAndStartsWithGated() {
        String path = DeckArchiveLayout.classpathAssetPath("deck-core", "aysle-cosm", "01.webp");
        assertThat(path).isEqualTo("gated/deck-core/decks/aysle-cosm/01.webp");
    }

    @Test
    void jpgFileNameDoesNotMatchTheWebpOnlyGatedAllowListByDesign() {
        String fileName = DeckArchiveLayout.cardAssetFileName(new DeckCard("01", "deck-core", 1), "jpg");
        String url = DeckArchiveLayout.gatedUrl("deck-core", "aysle-cosm", fileName);
        String relativePath = url.substring("/gated/deck-core".length());
        assertThat(RELATIVE_PATH_PATTERN.matcher(relativePath).matches())
                .as("jpg must never be individually addressable through /gated/**")
                .isFalse();
    }
}
