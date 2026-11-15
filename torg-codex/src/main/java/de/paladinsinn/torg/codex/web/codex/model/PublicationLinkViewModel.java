/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

/**
 * View model for a source publication attribution link at the bottom/sidebar of an entry detail page.
 *
 * @param codexId    product codex id
 * @param name       display title
 * @param detailPath codex publication detail URL (nullable when publication metadata is absent)
 * @param storeUrl   external DriveThruRPG product URL (nullable)
 */
public record PublicationLinkViewModel(
        String codexId,
        String name,
        String detailPath,
        String storeUrl) {
}
