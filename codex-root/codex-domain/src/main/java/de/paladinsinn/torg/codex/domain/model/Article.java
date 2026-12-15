/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Framework-independent domain model for a standalone article (changelog, credits, rules notes).
 *
 * <p>Articles ship with the application as Markdown files (ADR-045). They are no catalog entry: they carry no
 * clearance, no products and no tags. {@code text} is the raw, un-rendered markup without the file's front matter;
 * product-gate censorship and markup rendering remain an adapter concern, exactly as for catalog text.
 *
 * @param id    stable identifier, kept from the former database row so API clients keep their references
 * @param slug  reader path segment ({@code /articles/<slug>}), the file name without its extension
 * @param title displayed page title
 * @param text  raw markup body
 */
public record Article(
    @NotNull UUID id,
    @NotNull String slug,
    @NotNull String title,
    String text
) {
}
