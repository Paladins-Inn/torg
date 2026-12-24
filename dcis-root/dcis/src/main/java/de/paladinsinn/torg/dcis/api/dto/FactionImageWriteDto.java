/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.UUID;

/**
 * Sets an image of a faction (ADR-042, ADR-043). At most one of {@code imageId} and {@code sourceUrl} is given; with
 * neither, the image stays and only the alternative text changes.
 *
 * @param imageId      an image that the caller uploaded to {@code POST /api/images} before.
 * @param sourceUrl    the https URL of the image on another website; the server downloads it once and stores a copy.
 * @param alt          the alternative text.
 * @param historyEntry the text of the history entry; absent or blank for the default text (ADR-053).
 */
public record FactionImageWriteDto(UUID imageId, String sourceUrl, String alt, String historyEntry) {
}
