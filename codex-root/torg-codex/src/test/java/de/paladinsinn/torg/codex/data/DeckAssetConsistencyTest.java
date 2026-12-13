/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Keeps the committed deck metadata CSVs in sync with the local, git-ignored {@code gated/}
 * artwork tree (ADR-032): for every row of {@code torg_deck_card.csv}, both the {@code .webp} and
 * {@code .jpg} card assets exist at their lowercased path, and every deck has a {@code back.webp}/
 * {@code back.jpg} under every one of its distinct source publications.
 *
 * <p>Skipped in a public checkout, where {@code gated/} is absent because it holds proprietary
 * artwork that is never pushed to GitHub.
 */
class DeckAssetConsistencyTest {

    private record CardRow(String deckSlug, String cardCode, String publicationCodexId) {
    }

    private static List<CardRow> cardRows;

    @BeforeAll
    static void loadRows() throws IOException {
        Map<String, String> deckNameToSlug = readDeckSlugsById();
        cardRows = new ArrayList<>();
        try (BufferedReader reader = csvReader("db/load/torg_deck_card.csv")) {
            String line = reader.readLine(); // header
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] cols = line.split(";", -1);
                String deckSlug = deckNameToSlug.get(cols[0]);
                cardRows.add(new CardRow(deckSlug, cols[1], cols[2]));
            }
        }
    }

    private static Map<String, String> readDeckSlugsById() throws IOException {
        Map<String, String> byId = new HashMap<>();
        try (BufferedReader reader = csvReader("db/load/torg_deck.csv")) {
            String line = reader.readLine(); // header
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] cols = line.split(";", -1);
                byId.put(cols[0], cols[1]);
            }
        }
        return byId;
    }

    private static BufferedReader csvReader(final String classpath) throws IOException {
        return new BufferedReader(new InputStreamReader(
                new ClassPathResource(classpath).getInputStream(), StandardCharsets.UTF_8));
    }

    private static void assumeGatedAssetsPresent() {
        assumeTrue(new ClassPathResource("gated").exists(), "gated/ artwork is not present in this checkout");
    }

    @Test
    void everyCardsWebpAndJpgAssetExistAtItsLowercasedPath() {
        assumeGatedAssetsPresent();
        List<String> missing = new ArrayList<>();
        for (CardRow row : cardRows) {
            for (String ext : new String[]{"webp", "jpg"}) {
                String fileName = row.cardCode().toLowerCase(Locale.ROOT) + "." + ext;
                String path = "gated/" + row.publicationCodexId() + "/decks/" + row.deckSlug() + "/" + fileName;
                if (!new ClassPathResource(path).exists()) {
                    missing.add(path);
                }
            }
        }
        assertThat(missing).isEmpty();
    }

    @Test
    void everyDeckHasABackImageUnderEveryOneOfItsSourcePublications() {
        assumeGatedAssetsPresent();
        Map<String, Set<String>> publicationsByDeck = new HashMap<>();
        for (CardRow row : cardRows) {
            publicationsByDeck.computeIfAbsent(row.deckSlug(), k -> new TreeSet<>()).add(row.publicationCodexId());
        }

        List<String> missing = new ArrayList<>();
        publicationsByDeck.forEach((deckSlug, publications) -> publications.forEach(publication -> {
            for (String ext : new String[]{"webp", "jpg"}) {
                String path = "gated/" + publication + "/decks/" + deckSlug + "/back." + ext;
                if (!new ClassPathResource(path).exists()) {
                    missing.add(path);
                }
            }
        }));
        assertThat(missing).isEmpty();
    }
}
