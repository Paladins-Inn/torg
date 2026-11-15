/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Outcome classification of single-entry detail lookups across product-bound and public reference
 * catalog areas (FR-017, SC-008).
 */
@Getter
@RequiredArgsConstructor
public enum DetailAccessOutcome {
    DRM_GRANTED("drm-granted"),
    PUBLIC_REFERENCE("public-reference"),
    TEASER("teaser"),
    NOT_FOUND("not-found");

    private final String tag;
}
