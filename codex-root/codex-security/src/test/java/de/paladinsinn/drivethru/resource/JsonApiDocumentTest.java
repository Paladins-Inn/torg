/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.resource;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JsonApiDocument#getAttributes()}.
 */
class JsonApiDocumentTest {

    @Test
    void unwrapsPrimaryResourceAttributesWhenPresent() {
        JsonApiDocument<String> document = new JsonApiDocument<>();
        assertThat(document.getAttributes()).isEmpty();

        JsonApiResource<String> data = new JsonApiResource<>();
        document.setData(data);
        assertThat(document.getAttributes()).isEmpty();

        data.setAttributes("attributes");
        assertThat(document.getAttributes()).contains("attributes");
    }
}
