/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import java.util.Optional;

/**
 * Driven port for reading gated publication assets, such as card art, wherever they live (ADR-046). A path is relative
 * to the asset root: {@code <codexId>/<path>}, for example {@code deck-core/decks/aysle-cosm/01.webp}, as
 * {@code de.paladinsinn.torg.codex.domain.deck.DeckArchiveLayout#assetPath} produces it. Both read paths use this
 * port: single assets below {@code /gated/**} (ADR-031) and the deck archives (ADR-032).
 */
public interface GatedAssetPort {

    /**
     * Cheap existence check, used to pre-flight an archive plan before any byte is streamed.
     *
     * @param assetPath the path relative to the asset root
     * @return whether a readable asset exists at the path
     */
    boolean exists(String assetPath);

    /**
     * Reads the bytes of one asset.
     *
     * @param assetPath the path relative to the asset root
     * @return the asset bytes, or empty if no readable asset exists at the path
     */
    Optional<byte[]> read(String assetPath);
}
