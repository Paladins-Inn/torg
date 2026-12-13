/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import java.util.Optional;

/**
 * Driven port for reading deck card art bytes from wherever {@code /gated/**} assets live
 * (ADR-032). {@code classpathPath} is the full path produced by
 * {@code de.paladinsinn.torg.codex.domain.deck.DeckArchiveLayout#classpathAssetPath}, including the
 * leading {@code gated/} segment.
 */
public interface DeckAssetPort {

    /**
     * Cheap existence check, used to pre-flight an archive plan before any byte is streamed.
     *
     * @param classpathPath the full classpath-relative asset path
     * @return whether the asset exists
     */
    boolean exists(String classpathPath);

    /**
     * Reads one asset's bytes, used lazily while an archive is being streamed.
     *
     * @param classpathPath the full classpath-relative asset path
     * @return the asset bytes, or empty if it does not exist
     */
    Optional<byte[]> read(String classpathPath);
}
