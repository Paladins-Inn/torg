/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * The data of the published events of the factions (ADR-003, event catalogue): what an anonymous reader sees, with the
 * publications and the addresses of the images, which are public (ADR-019, ADR-042).
 *
 * @param id           the id of the faction; also {@code ce-subject}.
 * @param revision     the revision, which grows with every change and with the deletion.
 * @param deleted      the time of the deletion, or {@code null}.
 * @param slug         the stable slug.
 * @param name         the name.
 * @param restricted   whether an anonymous reader sees only a purchase teaser; {@code cosm}, {@code systemName}, and
 *                     {@code description} are then {@code null} because they are hidden, not because they are empty.
 * @param cosm         the slug of the cosm, or {@code null} if hidden.
 * @param systemName   the name of the information system, or {@code null} for none or if hidden.
 * @param description  the description as Markdown source, or {@code null} for none or if censored.
 * @param publications the codex ids of the publications, sorted.
 * @param logoUrl      the absolute address of the logo, or {@code null} for none.
 * @param faviconUrl   the absolute address of the favicon, or {@code null} for none.
 * @param iconUrl      the absolute address of the icon, or {@code null} for none.
 */
public record FactionData(UUID id, long revision, OffsetDateTime deleted, String slug, String name, boolean restricted,
                          String cosm, String systemName, String description, List<String> publications,
                          String logoUrl, String faviconUrl, String iconUrl) {
}
