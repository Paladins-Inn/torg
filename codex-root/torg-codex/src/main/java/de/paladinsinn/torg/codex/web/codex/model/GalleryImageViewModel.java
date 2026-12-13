/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

/**
 * One image rendered inside a {@link GallerySectionViewModel} on a detail page (ADR-032).
 *
 * @param url         the image URL
 * @param altText     non-empty alternative text for assistive technology
 * @param sourceLabel human-readable origin of the image (e.g. a source publication's name)
 */
public record GalleryImageViewModel(String url, String altText, String sourceLabel) {
}
