/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.DeckArchiveFormat;
import de.paladinsinn.torg.codex.application.port.in.DeckArchivePlan;
import de.paladinsinn.torg.codex.application.port.in.DeckArchivePlan.PlannedEntry;
import de.paladinsinn.torg.codex.application.port.out.DeckAssetPort;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Covers the failure path of {@link DeckArchiveAssembler#write} when a planned asset, verified
 * to exist during pre-flight, can no longer be read while the archive is being streamed.
 */
class DeckArchiveAssemblerCoverageTest {

    private static final String VANISHED_PATH = "gated/deck-core/decks/aysle-cosm/01.webp";

    /** Reports every asset as present but returns nothing on read -- the asset "vanished". */
    private static final DeckAssetPort VANISHING_ASSETS = new DeckAssetPort() {
        @Override
        public boolean exists(final String classpathPath) {
            return true;
        }

        @Override
        public Optional<byte[]> read(final String classpathPath) {
            return Optional.empty();
        }
    };

    @Test
    void anAssetThatVanishedMidStreamFailsWithAnIoExceptionNamingThePath() {
        DeckArchivePlan plan = new DeckArchivePlan("aysle-cosm", DeckArchiveFormat.CARDS_WEBP,
                "torg-codex-aysle-cosm-webp.zip",
                List.of(new PlannedEntry("aysle-cosm/01.webp", VANISHED_PATH)),
                "README.txt", "Torg Codex - Aysle - Cosm Deck\n");

        assertThatThrownBy(() -> new DeckArchiveAssembler(VANISHING_ASSETS).write(plan, new ByteArrayOutputStream()))
                .isInstanceOf(IOException.class)
                .hasMessage("Deck asset vanished mid-stream: " + VANISHED_PATH);
    }
}
