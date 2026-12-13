/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.resource;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JsonApiLinks#hasNext()}.
 */
class JsonApiLinksTest {

    @ParameterizedTest
    @CsvSource(nullValues = "NULL", value = {
        "NULL, false",
        "'   ', false",
        "/api/vBeta/order_products?page=2, true"
    })
    void reportsANextPageOnlyForNonBlankLinks(final String next, final boolean expected) {
        JsonApiLinks links = new JsonApiLinks();
        links.setNext(next);

        assertThat(links.hasNext()).isEqualTo(expected);
    }
}
