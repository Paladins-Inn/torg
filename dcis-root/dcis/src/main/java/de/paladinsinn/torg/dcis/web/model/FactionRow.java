/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * A faction in the list.
 *
 * @param url  the detail page, addressed by the slug.
 * @param slug the slug.
 * @param name the display name.
 * @param cosm the cosm as badge.
 */
public record FactionRow(String url, String slug, String name, CosmBadge cosm) {
}
