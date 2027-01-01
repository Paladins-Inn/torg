/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.resource;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JsonApiCollectionDocument#getAttributesList()}.
 */
class JsonApiCollectionDocumentTest {

    @Test
    void returnsAnEmptyListWithoutData() {
        assertThat(new JsonApiCollectionDocument<String>().getAttributesList()).isEmpty();
    }

    @Test
    void unwrapsAttributesSkippingNullResourcesAndNullAttributes() {
        List<JsonApiResource<String>> data = new ArrayList<>();
        data.add(resource("first"));
        data.add(null);
        data.add(resource(null));
        data.add(resource("second"));
        JsonApiCollectionDocument<String> document = new JsonApiCollectionDocument<>();
        document.setData(data);

        assertThat(document.getAttributesList()).containsExactly("first", "second");
    }

    private static JsonApiResource<String> resource(final String attributes) {
        JsonApiResource<String> resource = new JsonApiResource<>();
        resource.setAttributes(attributes);
        return resource;
    }
}
