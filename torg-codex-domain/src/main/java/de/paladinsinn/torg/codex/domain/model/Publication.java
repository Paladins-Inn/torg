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
 * <p>The cover image is served locally from {@code static/covers/<primaryProductId>.webp}
 * rather than fetched from DriveThruRPG, so it renders correctly even for callers who are
 * offline from, or blocked by, that third party.
 */
public record Publication(
    @NotNull UUID id,
    @NotNull String codexId,
    @NotNull String name,
    int primaryProductId,
    String thirdParty,
    Set<Integer> productIds
) implements CatalogEntry {

    private static final String LOCAL_COVERS_BASE = "/covers/";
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
     * Returns the local cover-image URL for this publication, based on the
     * {@code primaryProductId}. Used as both the full cover and the card/detail thumbnail.
     *
     * @return the cover-image URL, or {@code null} when no DriveThruRPG product id is assigned
     */
    public String coverURL() {
        return primaryProductId > 0 ? LOCAL_COVERS_BASE + primaryProductId + ".webp" : null;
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
