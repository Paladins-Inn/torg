/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.SourceKind;

import java.util.UUID;

/**
 * An option of the picker of the DCIS links (ADR-065).
 *
 * @param kind the kind of the source object.
 * @param id   the DCIS id.
 * @param name the name.
 * @param url  the URL of the object in the DCIS, for the Markdown link.
 */
public record DcisLinkOption(SourceKind kind, UUID id, String name, String url) {
}
