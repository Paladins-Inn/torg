/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.DeckArchivePlan;
import de.paladinsinn.torg.codex.application.port.in.DeckArchivePlan.PlannedEntry;
import de.paladinsinn.torg.codex.application.port.out.DeckAssetPort;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.attribute.FileTime;
import java.util.Objects;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Writes a {@link DeckArchivePlan} to a ZIP stream (ADR-032). Framework-free (only
 * {@code java.util.zip}/{@code java.io}, which {@code ApplicationPurityArchitectureTest} permits
 * in {@code codex-application}).
 *
 * <p>Images are {@link ZipEntry#STORED} with precomputed size/CRC -- WebP and JPEG are already
 * entropy-coded, so deflating them would spend CPU for no size benefit, and {@code STORED}
 * maximises extraction-tool compatibility. The manifest entry ({@code README.txt} or
 * {@code deck.yaml}) uses the stream's default deflated method. Every entry carries an epoch
 * timestamp, so the archive produced for a given (deck, format, ownership set) is byte-identical
 * across runs.
 *
 * <p>Assets are read lazily, one at a time, directly into the stream -- peak heap is one card's
 * bytes, not the whole archive.
 */
public final class DeckArchiveAssembler {

    private static final FileTime EPOCH = FileTime.fromMillis(0);

    private final DeckAssetPort assets;

    public DeckArchiveAssembler(final DeckAssetPort assets) {
        this.assets = Objects.requireNonNull(assets, "assets");
    }

    /**
     * Writes the plan's entries, then its manifest, to {@code out}. The caller owns {@code out}
     * and must close it; this method closes only the {@link ZipOutputStream} it wraps around it.
     *
     * @param plan the fully-resolved, pre-flighted archive plan
     * @param out  the sink to write the ZIP bytes to
     * @throws IOException if the sink rejects a write (e.g. the client disconnected) or a planned
     *                      asset -- verified to exist moments earlier -- can no longer be read
     */
    public void write(final DeckArchivePlan plan, final OutputStream out) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(out);
        for (PlannedEntry entry : plan.entries()) {
            byte[] data = assets.read(entry.classpathPath())
                    .orElseThrow(() -> new IOException("Deck asset vanished mid-stream: " + entry.classpathPath()));
            writeStoredEntry(zip, entry.entryName(), data);
        }
        writeManifestEntry(zip, plan.manifestEntryName(), plan.manifestText());
        zip.finish();
    }

    private void writeStoredEntry(final ZipOutputStream zip, final String name, final byte[] data) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(data.length);
        entry.setCompressedSize(data.length);
        CRC32 crc = new CRC32();
        crc.update(data);
        entry.setCrc(crc.getValue());
        stampEpoch(entry);
        zip.putNextEntry(entry);
        zip.write(data);
        zip.closeEntry();
    }

    private void writeManifestEntry(final ZipOutputStream zip, final String name, final String text) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        stampEpoch(entry);
        zip.putNextEntry(entry);
        zip.write(text.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private void stampEpoch(final ZipEntry entry) {
        entry.setLastModifiedTime(EPOCH);
        entry.setLastAccessTime(EPOCH);
        entry.setCreationTime(EPOCH);
    }
}
