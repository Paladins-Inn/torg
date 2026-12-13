/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The three deck archive flavors (ADR-032). {@code FOUNDRY_SDF} always packages WebP images,
 * matching the predecessor site.
 */
@Getter
@RequiredArgsConstructor
public enum DeckArchiveFormat {
    CARDS_WEBP("webp", false),
    CARDS_JPG("jpg", false),
    FOUNDRY_SDF("webp", true);

    private final String cardExtension;
    private final boolean sdf;
}
