/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the value semantics of {@link CatalogProduct}.
 */
class CatalogProductTest {

    private static final int PRODUCT_ID = 42;

    @Test
    void exposesComponentsAndValueEquality() {
        CatalogProduct product = new CatalogProduct(PRODUCT_ID, "Core Rules", "/covers/42.webp");

        assertThat(product.id()).isEqualTo(PRODUCT_ID);
        assertThat(product.name()).isEqualTo("Core Rules");
        assertThat(product.coverUrl()).isEqualTo("/covers/42.webp");
        assertThat(product).isEqualTo(new CatalogProduct(PRODUCT_ID, "Core Rules", "/covers/42.webp"));
    }
}
