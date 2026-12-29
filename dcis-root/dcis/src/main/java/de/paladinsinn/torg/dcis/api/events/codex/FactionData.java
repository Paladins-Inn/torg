/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.codex;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/**
 * The data of an event of a faction of the Torg Codex, as far as the DCIS uses it: what an anonymous reader sees there.
 * Unknown fields are ignored, so that the Torg Codex can add some.
 *
 * @param id          the ID of the faction, the same in both systems.
 * @param revision    the revision, which grows with every change.
 * @param slug        the slug.
 * @param name        the name.
 * @param restricted  whether cosm, system name, and description are hidden.
 * @param cosm        the slug of the cosm, or {@code null} if hidden.
 * @param systemName  the system name, or {@code null} for none or if hidden.
 * @param description the description with the markup of the Torg Codex, or {@code null} for none or if hidden.
 * @param logoUrl     the address of the logo, or {@code null} for none.
 * @param faviconUrl  the address of the favicon, or {@code null} for none.
 * @param iconUrl     the address of the icon, the symbol image of the DCIS, or {@code null} for none.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record FactionData(UUID id, long revision, String slug, String name, boolean restricted, String cosm,
                          String systemName, String description, String logoUrl, String faviconUrl, String iconUrl) {
}
