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
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeckArchiveAssemblerTest {

    private static final DeckAssetPort FIXED_ASSETS = new DeckAssetPort() {
        private final Map<String, byte[]> files = Map.of(
                "gated/deck-core/decks/aysle-cosm/01.webp", new byte[]{1, 2, 3},
                "gated/deck-core/decks/aysle-cosm/02.webp", new byte[]{4, 5});

        @Override
        public boolean exists(final String classpathPath) {
            return files.containsKey(classpathPath);
        }

        @Override
        public Optional<byte[]> read(final String classpathPath) {
            return Optional.ofNullable(files.get(classpathPath));
        }
    };

    private DeckArchivePlan samplePlan() {
        return new DeckArchivePlan("aysle-cosm", DeckArchiveFormat.CARDS_WEBP, "torg-codex-aysle-cosm-webp.zip",
                List.of(
                        new PlannedEntry("aysle-cosm/01.webp", "gated/deck-core/decks/aysle-cosm/01.webp"),
                        new PlannedEntry("aysle-cosm/02.webp", "gated/deck-core/decks/aysle-cosm/02.webp")),
                "README.txt", "Torg Codex - Aysle - Cosm Deck\n");
    }

    @Test
    void writesExactEntryNamesInOrderWithStoredImagesAndDeflatedManifest() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DeckArchiveAssembler(FIXED_ASSETS).write(samplePlan(), out);

        List<ZipEntry> entries = new java.util.ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(new java.io.ByteArrayInputStream(out.toByteArray()))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries.add(entry);
            }
        }

        assertThat(entries).extracting(ZipEntry::getName)
                .containsExactly("aysle-cosm/01.webp", "aysle-cosm/02.webp", "README.txt");
        assertThat(entries.get(0).getMethod()).isEqualTo(ZipEntry.STORED);
        assertThat(entries.get(0).getSize()).isEqualTo(3L);
        assertThat(entries.get(2).getMethod()).isNotEqualTo(ZipEntry.STORED);
    }

    @Test
    void everyEntryCarriesTheEpochTimestamp() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DeckArchiveAssembler(FIXED_ASSETS).write(samplePlan(), out);

        try (ZipInputStream zip = new ZipInputStream(new java.io.ByteArrayInputStream(out.toByteArray()))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                assertThat(entry.getLastModifiedTime().toMillis()).as(entry.getName()).isZero();
            }
        }
    }

    @Test
    void manifestContentIsWrittenVerbatim() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DeckArchiveAssembler(FIXED_ASSETS).write(samplePlan(), out);

        try (ZipInputStream zip = new ZipInputStream(new java.io.ByteArrayInputStream(out.toByteArray()))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if ("README.txt".equals(entry.getName())) {
                    assertThat(new String(zip.readAllBytes(), StandardCharsets.UTF_8))
                            .isEqualTo("Torg Codex - Aysle - Cosm Deck\n");
                    return;
                }
            }
            throw new AssertionError("README.txt entry not found");
        }
    }

    @Test
    void writingTheSamePlanTwiceProducesByteIdenticalOutput() throws IOException {
        ByteArrayOutputStream first = new ByteArrayOutputStream();
        ByteArrayOutputStream second = new ByteArrayOutputStream();
        DeckArchiveAssembler assembler = new DeckArchiveAssembler(FIXED_ASSETS);
        assembler.write(samplePlan(), first);
        assembler.write(samplePlan(), second);

        assertThat(first.toByteArray()).isEqualTo(second.toByteArray());
    }

    @Test
    void anIoExceptionFromTheSinkPropagatesUnswallowed() {
        OutputStream throwingSink = new OutputStream() {
            @Override
            public void write(final int b) throws IOException {
                throw new IOException("client disconnected");
            }
        };

        assertThatThrownBy(() -> new DeckArchiveAssembler(FIXED_ASSETS).write(samplePlan(), throwingSink))
                .isInstanceOf(IOException.class);
    }
}
