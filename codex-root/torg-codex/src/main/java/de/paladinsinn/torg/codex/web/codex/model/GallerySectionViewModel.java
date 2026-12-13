/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import java.util.List;

/**
 * One image gallery section on a detail page (ADR-032), rendered via
 * {@code codex/fragments/imageGallery.jte} with a shared full-size preview
 * ({@code codex/fragments/imageLightbox.jte}).
 *
 * @param title  section heading
 * @param images ordered, already-access-filtered images
 */
public record GallerySectionViewModel(String title, List<GalleryImageViewModel> images) {
}
