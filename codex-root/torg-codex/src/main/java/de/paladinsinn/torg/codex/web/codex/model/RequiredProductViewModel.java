/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

/**
 * View model for a single unlocking publication in a restricted entry's purchase teaser (FR-011).
 *
 * @param codexId         assigned product codex id
 * @param displayName     publication title (or humanized codex id fallback)
 * @param publicationPath codex publication detail URL (nullable when no publication row exists)
 * @param coverUrl        DriveThruRPG cover image URL (nullable)
 * @param storeUrl        DriveThruRPG product purchase URL (nullable)
 */
public record RequiredProductViewModel(
        String codexId,
        String displayName,
        String publicationPath,
        String coverUrl,
        String storeUrl) {
}
