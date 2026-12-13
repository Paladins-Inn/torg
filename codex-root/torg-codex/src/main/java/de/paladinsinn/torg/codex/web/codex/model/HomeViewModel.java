/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;

import java.util.List;

/**
 * View model for the landing overview page {@code GET /} (FR-001, FR-015).
 *
 * @param nav                 shared global navigation model
 * @param categories          all 18 catalog areas with accessible entry counts
 * @param ownedPublications   publications owned by the current caller
 * @param missingPublications unowned publications available for discovery
 * @param unlockedPercent     rounded percentage (0..100) of known publications owned
 */
public record HomeViewModel(
        NavContextViewModel nav,
        List<CategoryCard> categories,
        List<PublicationCard> ownedPublications,
        List<PublicationCard> missingPublications,
        int unlockedPercent) {

    /**
     * Summary card for one catalog area on the landing page.
     *
     * @param area            catalog area
     * @param accessibleCount count of entries accessible to the current caller
     */
    public record CategoryCard(CatalogArea area, int accessibleCount) {
    }

    /**
     * Publication tile on the landing page and in the publication overview.
     *
     * @param codexId    publication codex id (used for element ids only, never displayed)
     * @param name       publication title
     * @param detailPath codex publication detail URL
     * @param publisher  publisher or Infiniverse author label
     * @param coverUrl   DriveThruRPG cover image URL (nullable)
     * @param storeUrl   DriveThruRPG product page URL (nullable)
     * @param thumbnail  DriveThruRPG 140px thumbnail URLs (nullable)
     * @param thirdParty {@code true} for Infiniverse (third-party) content, {@code false} for Ulisses Spiele content
     * @param owned      {@code true} when the signed-in caller owns the publication on DriveThruRPG
     */
    public record PublicationCard(
            String codexId,
            String name,
            String detailPath,
            String publisher,
            String coverUrl,
            String storeUrl,
            PublicationThumbnailViewModel thumbnail,
            boolean thirdParty,
            boolean owned) {

        /**
         * Creates an Ulisses Spiele tile that is not marked as owned.
         *
         * @param codexId    publication codex id
         * @param name       publication title
         * @param detailPath codex publication detail URL
         * @param publisher  publisher label
         * @param coverUrl   cover image URL (nullable)
         * @param storeUrl   DriveThruRPG product page URL (nullable)
         * @param thumbnail  thumbnail URLs (nullable)
         */
        public PublicationCard(
                final String codexId,
                final String name,
                final String detailPath,
                final String publisher,
                final String coverUrl,
                final String storeUrl,
                final PublicationThumbnailViewModel thumbnail) {
            this(codexId, name, detailPath, publisher, coverUrl, storeUrl, thumbnail, false, false);
        }

        /**
         * Returns the CSS class of the publisher logo ({@code /icons/third_party.webp} for Infiniverse content,
         * {@code /icons/torg_logo.webp} for Ulisses Spiele content).
         *
         * @return the logo CSS class
         */
        public String logoClass() {
            return thirdParty ? "publication-tile-logo-infiniverse" : "publication-tile-logo-ulisses";
        }

        /**
         * Returns the alternative text of the publisher logo.
         *
         * @return {@code "Infiniverse"} for third-party content, otherwise {@code "Ulisses Spiele"}
         */
        public String logoAlt() {
            return thirdParty ? "Infiniverse" : "Ulisses Spiele";
        }

        /**
         * Returns the primary thumbnail URL, or {@code null} when unavailable.
         *
         * @return primary thumbnail URL or {@code null}
         */
        public String thumbnailUrl() {
            return thumbnail != null ? thumbnail.url() : null;
        }

        /**
         * Returns the fallback PNG thumbnail URL, or {@code null} when unavailable.
         *
         * @return fallback thumbnail URL or {@code null}
         */
        public String thumbnailFallbackUrl() {
            return thumbnail != null ? thumbnail.fallbackUrl() : null;
        }
    }
}
