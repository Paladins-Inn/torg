/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.adapter.out.http;

import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.products.Product;
import de.paladinsinn.torg.codex.domain.model.CatalogProduct;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link DriveThruRpgProductAdapter} mapping wire products to {@link CatalogProduct}.
 */
class DriveThruRpgProductAdapterTest {

    private static final int PRODUCT_ID = 910_001;

    private final DriveThruRPGService service = mock(DriveThruRPGService.class);
    private final DriveThruRpgProductAdapter adapter = new DriveThruRpgProductAdapter(service);

    @Test
    void mapsFoundProductsToTheDomainType() {
        Product product = new Product();
        product.setProductsId(PRODUCT_ID);
        product.setProductsName("Core Rules");
        product.setCoverURL("9100/910001.jpg");
        when(service.getProduct("910001")).thenReturn(Optional.of(product));

        assertThat(adapter.findProduct("910001")).contains(
                new CatalogProduct(PRODUCT_ID, "Core Rules", "https://api.drivethrurpg.com/images/9100/910001.jpg"));
    }

    @Test
    void returnsEmptyForUnknownProducts() {
        when(service.getProduct("0")).thenReturn(Optional.empty());

        assertThat(adapter.findProduct("0")).isEmpty();
    }
}
