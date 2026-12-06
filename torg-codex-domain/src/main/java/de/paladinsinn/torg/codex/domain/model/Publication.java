/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import jakarta.validation.constraints.NotNull;

import java.util.Set;
import java.util.UUID;

/**
 * Framework-independent domain model for a published Torg Eternity product.
 *
 * <p>The cover-image URL is derived exactly as in persistence, from the
 * {@code primaryProductId}.
 */
public record Publication(
    @NotNull UUID id,
    @NotNull String codexId,
    @NotNull String name,
    int primaryProductId,
    String thirdParty,
    Set<Integer> productIds
) implements CatalogEntry {

    private static final String DRIVETHRURPG_COVER_BASE = "https://www.drivethrurpg.com/images/3444/";
    private static final String DRIVETHRURPG_PRODUCT_BASE = "https://www.drivethrurpg.com/product/";

    @Override
    public CatalogArea catalogArea() {
        return CatalogArea.PUBLICATION;
    }

    @Override
    public String slug() {
        String byCodexId = CatalogSlugs.normalize(codexId);
        return byCodexId.isEmpty() ? CatalogSlugs.normalize(name) : byCodexId;
    }

    @Override
    public Set<String> productCodexIds() {
        return codexId == null || codexId.isBlank() ? Set.of() : Set.of(codexId.trim());
    }

    /**
     * Returns the DriveThruRPG cover-image URL for this publication, based on the
     * {@code primaryProductId}.
     *
     * @return the cover-image URL
     */
    public String coverURL() {
        return DRIVETHRURPG_COVER_BASE + primaryProductId + ".jpg";
    }

    /**
     * Returns the DriveThruRPG 140-pixel JPEG thumbnail URL when {@code primaryProductId > 0}.
     *
     * @return primary thumbnail URL, or {@code null} when no DriveThruRPG product id is assigned
     */
    public String thumbnailUrl() {
        return primaryProductId > 0 ? DRIVETHRURPG_COVER_BASE + primaryProductId + "-thumb140.jpg" : null;
    }

    /**
     * Returns the DriveThruRPG 140-pixel PNG fallback thumbnail URL when {@code primaryProductId > 0}.
     *
     * @return fallback thumbnail URL, or {@code null} when no DriveThruRPG product id is assigned
     */
    public String thumbnailFallbackUrl() {
        return primaryProductId > 0 ? DRIVETHRURPG_COVER_BASE + primaryProductId + "-thumb140.png" : null;
    }

    /**
     * Returns the DriveThruRPG product page URL when {@code primaryProductId > 0}.
     *
     * @return product URL, or {@code null} when no DriveThruRPG product id is assigned
     */
    public String productUrl() {
        return primaryProductId > 0 ? DRIVETHRURPG_PRODUCT_BASE + primaryProductId : null;
    }
}
