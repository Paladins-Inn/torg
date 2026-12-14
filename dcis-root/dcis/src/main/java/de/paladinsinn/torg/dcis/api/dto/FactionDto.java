/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

/**
 * A faction (tenant): the language-neutral slug and its display name in the language of the request.
 *
 * @param slug the slug, e.g. {@code delphi-council}.
 * @param name the display name.
 */
public record FactionDto(String slug, String name) {
}
