/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.UUID;

/**
 * An image of a faction (ADR-042, ADR-043): a copy in the shared image function.
 *
 * @param url       the image URL of the DCIS, {@code /images/} and the image id; clients load the image only from there.
 * @param imageId   the id of the image in the shared image function.
 * @param sourceUrl the https URL the image was imported from, for traceability only; absent for an upload.
 * @param alt       the alternative text; absent if none is given.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FactionImageDto(String url, UUID imageId, String sourceUrl, String alt) {
}
