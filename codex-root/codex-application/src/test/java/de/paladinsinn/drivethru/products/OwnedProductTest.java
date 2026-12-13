/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.products;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the optional-returning and id-normalizing accessors of {@link OwnedProduct}.
 */
class OwnedProductTest {

    private static final int PRODUCT_ID = 910_001;
    private static final int YEAR = 2024;
    private static final int MONTH = 7;
    private static final int DAY = 16;

    @Test
    void normalizesMissingProductIdsToZero() {
        OwnedProduct product = new OwnedProduct();
        assertThat(product.getId()).isZero();

        product.setId(PRODUCT_ID);

        assertThat(product.getId()).isEqualTo(PRODUCT_ID);
        assertThat(product.getProductId()).isEqualTo(PRODUCT_ID);
    }

    @Test
    void parsesArchivedFlagsAndTreatsBlankValuesAsUnknown() {
        OwnedProduct product = new OwnedProduct();
        assertThat(product.getArchived()).isEmpty();

        product.setArchived("1");
        assertThat(product.getArchived()).contains("1");
        assertThat(product.getArchivedFlag()).isEqualTo(1);

        product.setArchived("  ");
        assertThat(product.getArchived()).isEmpty();

        product.setArchived("0");
        product.setArchived(null);
        assertThat(product.getArchivedFlag()).isNull();
    }

    @Test
    void exposesOptionalCoverUrlAndPurchaseDate() {
        OwnedProduct product = new OwnedProduct();
        assertThat(product.getCoverURL()).isEmpty();
        assertThat(product.getDatePurchased()).isEmpty();

        OffsetDateTime purchased = OffsetDateTime.of(YEAR, MONTH, DAY, 0, 0, 0, 0, ZoneOffset.UTC);
        product.setCoverURL("https://cdn.example.invalid/cover.jpg");
        product.setDatePurchased(purchased);

        assertThat(product.getCoverURL()).contains("https://cdn.example.invalid/cover.jpg");
        assertThat(product.getDatePurchased()).contains(purchased);
    }
}
