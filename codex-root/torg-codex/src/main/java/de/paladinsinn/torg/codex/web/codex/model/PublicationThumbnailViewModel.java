/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

/**
 * Thumbnail URLs for a publication card or detail header.
 *
 * @param url         primary 140px JPEG thumbnail URL (nullable)
 * @param fallbackUrl fallback 140px PNG thumbnail URL (nullable)
 */
public record PublicationThumbnailViewModel(
        String url,
        String fallbackUrl) {
}
