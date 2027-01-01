/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.products;

import de.paladinsinn.drivethru.resource.JsonApiDocument;
import de.paladinsinn.drivethru.resource.JsonApiResource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link Product} accessors, image URL resolution, and JSON:API publisher enrichment.
 */
class ProductTest {

    private static final int PRODUCT_ID = 910_001;
    private static final int PUBLISHER_ID = 9_100;
    private static final int OTHER_PUBLISHER_ID = 9_200;
    private static final String PUBLISHER_NAME = "Fixture Publishing";

    @Test
    void exposesZeroForMissingNumericIdsAndStoresAssignedIds() {
        Product product = new Product();

        assertThat(product.getProductsId()).isZero();
        assertThat(product.getPublisherId()).isZero();

        product.setProductsId(PRODUCT_ID);
        product.setPublisherId(PUBLISHER_ID);

        assertThat(product.getProductsId()).isEqualTo(PRODUCT_ID);
        assertThat(product.getProductIdValue()).isEqualTo(PRODUCT_ID);
        assertThat(product.getPublisherId()).isEqualTo(PUBLISHER_ID);
        assertThat(product.getPublisherIdValue()).isEqualTo(PUBLISHER_ID);
    }

    @Test
    void prefersTheExplicitNameAndFallsBackToTheDescriptionName() {
        Product product = new Product();
        assertThat(product.getProductsName()).isNull();

        product.setProductsName("   ");
        assertThat(product.getProductsName()).isEqualTo("   ");

        Product.ProductDescription description = new Product.ProductDescription();
        description.setName("Described Name");
        description.setSlug("described-name");
        description.setShortDescription("short");
        product.setDescription(description);
        assertThat(product.getProductsName()).isEqualTo("Described Name");

        product.setProductsName("Explicit Name");
        assertThat(product.getProductsName()).isEqualTo("Explicit Name");
        assertThat(product.getDescription().getSlug()).isEqualTo("described-name");
        assertThat(product.getDescription().getShortDescription()).isEqualTo("short");
    }

    @ParameterizedTest
    @CsvSource(nullValues = "NULL", value = {
        "NULL, NULL",
        "'  ', '  '",
        "http://cdn.example.invalid/a.jpg, http://cdn.example.invalid/a.jpg",
        "https://cdn.example.invalid/a.jpg, https://cdn.example.invalid/a.jpg",
        "/9100/a.jpg, https://api.drivethrurpg.com/images/9100/a.jpg",
        "9100/a.jpg, https://api.drivethrurpg.com/images/9100/a.jpg"
    })
    void resolvesRelativeCoverPathsAgainstTheImageHost(final String raw, final String expected) {
        Product product = new Product();
        product.setCoverURL(raw);

        assertThat(product.getCoverURL()).isEqualTo(expected);
    }

    @Test
    void fromDocumentReturnsEmptyForMissingDocumentsOrData() {
        assertThat(Product.fromDocument(null)).isEmpty();
        assertThat(Product.fromDocument(new JsonApiDocument<>())).isEmpty();
    }

    @Test
    void fromDocumentKeepsAnExistingPublisherNameAndToleratesMissingIncludes() {
        Product named = product(PUBLISHER_ID);
        named.setPublisherName("Already Named");
        assertThat(Product.fromDocument(document(named, List.of(publisher("Publisher", PUBLISHER_ID, PUBLISHER_NAME)))))
                .hasValueSatisfying(product -> assertThat(product.getPublisherName()).isEqualTo("Already Named"));

        assertThat(Product.fromDocument(document(product(PUBLISHER_ID), null)))
                .hasValueSatisfying(product -> assertThat(product.getPublisherName()).isNull());
    }

    @Test
    void fromDocumentSkipsUnrelatedIncludedResourcesAndPicksTheMatchingPublisher() {
        List<JsonApiResource<Map<String, Object>>> included = new ArrayList<>();
        included.add(null);
        included.add(publisher("Product", PUBLISHER_ID, "Not a publisher"));
        JsonApiResource<Map<String, Object>> withoutAttributes = new JsonApiResource<>();
        withoutAttributes.setType("Publisher");
        included.add(withoutAttributes);
        included.add(publisher("Publisher", OTHER_PUBLISHER_ID, "Other Publisher"));
        included.add(publisher("Publisher", String.valueOf(OTHER_PUBLISHER_ID), "Other Publisher As Text"));
        Map<String, Object> nonTextName = new HashMap<>();
        nonTextName.put("publisherId", PUBLISHER_ID);
        nonTextName.put("name", PUBLISHER_ID);
        included.add(resource("Publisher", nonTextName));
        included.add(publisher("publisher", String.valueOf(PUBLISHER_ID), PUBLISHER_NAME));

        assertThat(Product.fromDocument(document(product(PUBLISHER_ID), included)))
                .hasValueSatisfying(product -> assertThat(product.getPublisherName()).isEqualTo(PUBLISHER_NAME));
    }

    @Test
    void fromDocumentMatchesNumericPublisherIds() {
        assertThat(Product.fromDocument(document(product(PUBLISHER_ID),
                List.of(publisher("Publisher", (long) PUBLISHER_ID, PUBLISHER_NAME)))))
                .hasValueSatisfying(product -> assertThat(product.getPublisherName()).isEqualTo(PUBLISHER_NAME));
    }

    @Test
    void fromDocumentAcceptsTheFirstPublisherWhenIdsCannotBeCompared() {
        assertThat(Product.fromDocument(document(product(0),
                List.of(publisher("Publisher", OTHER_PUBLISHER_ID, "Only Publisher")))))
                .hasValueSatisfying(product -> assertThat(product.getPublisherName()).isEqualTo("Only Publisher"));

        Map<String, Object> withoutId = new HashMap<>();
        withoutId.put("name", "Anonymous Publisher");
        assertThat(Product.fromDocument(document(product(PUBLISHER_ID), List.of(resource("Publisher", withoutId)))))
                .hasValueSatisfying(product -> assertThat(product.getPublisherName()).isEqualTo("Anonymous Publisher"));
    }

    private static Product product(final int publisherId) {
        Product product = new Product();
        product.setProductsId(PRODUCT_ID);
        product.setPublisherId(publisherId);
        return product;
    }

    private static JsonApiDocument<Product> document(
            final Product product, final List<JsonApiResource<Map<String, Object>>> included) {
        JsonApiResource<Product> data = new JsonApiResource<>();
        data.setType("Product");
        data.setAttributes(product);
        JsonApiDocument<Product> document = new JsonApiDocument<>();
        document.setData(data);
        document.setIncluded(included);
        return document;
    }

    private static JsonApiResource<Map<String, Object>> publisher(final String type, final Object id, final String name) {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("publisherId", id);
        attributes.put("name", name);
        return resource(type, attributes);
    }

    private static JsonApiResource<Map<String, Object>> resource(final String type, final Map<String, Object> attributes) {
        JsonApiResource<Map<String, Object>> resource = new JsonApiResource<>();
        resource.setType(type);
        resource.setAttributes(attributes);
        return resource;
    }
}
