/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.client;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import de.paladinsinn.drivethru.DriveThruWireMockFixtures;
import de.paladinsinn.drivethru.products.OwnedProduct;
import de.paladinsinn.drivethru.products.Product;
import de.paladinsinn.drivethru.publishers.Publisher;
import de.paladinsinn.drivethru.resource.DriveThruMessage;
import de.paladinsinn.drivethru.resource.DriveThruMultiMessage;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.ACCESS_TOKEN;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.APPLICATION_KEY;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.CORE_RULES_ID;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.JSON_API;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.PUBLISHER_ID;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.REFRESH_TOKEN;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.ROTATED_REFRESH_TOKEN;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.SOURCEBOOK_ID;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the compatibility default methods of {@link DriveThruRPGClient} on top of the declarative
 * HTTP exchanges against WireMock stubs (ADR-012).
 */
@WireMockTest
class DriveThruRPGClientTest {

    private static final int OK = 200;
    private static final int PAGE_SIZE = 2;
    private static final String EMPTY_PATH = "/api/vBeta/publishers/empty";

    private SimpleMeterRegistry registry;
    private DriveThruRPGClient client;

    @BeforeEach
    void setUp(final WireMockRuntimeInfo wireMock) {
        registry = new SimpleMeterRegistry();
        client = DriveThruWireMockFixtures.client(wireMock, registry);
    }

    @AfterEach
    void tearDown() {
        registry.close();
    }

    @Test
    void legacyTokenEnvelopeAcceptsBearerPrefixedAndRawApplicationKeys() {
        DriveThruMessage<LinkedHashMap<String, String>> prefixed = client.getToken("Bearer " + APPLICATION_KEY);
        DriveThruMessage<LinkedHashMap<String, String>> raw = client.getToken(APPLICATION_KEY);

        assertThat(prefixed.getData()).hasValueSatisfying(data -> assertThat(data).containsEntry("access_token", ACCESS_TOKEN));
        assertThat(raw.getMessage()).containsExactly(Map.entry("access_token", ACCESS_TOKEN));
        verify(2, postRequestedFor(urlPathEqualTo("/api/vBeta/auth_key"))
                .withQueryParam("applicationKey", equalTo(APPLICATION_KEY))
                .withRequestBody(equalToJson("{}")));
    }

    @Test
    void refreshTokenSendsTheRefreshCookie() {
        assertThat(client.refreshToken(REFRESH_TOKEN).getRefreshToken()).isEqualTo(ROTATED_REFRESH_TOKEN);

        verify(postRequestedFor(urlPathEqualTo("/api/vBeta/auth/refresh"))
                .withHeader("Cookie", equalTo("refreshToken=" + REFRESH_TOKEN)));
    }

    @Test
    void legacyOwnedProductsEnvelopeUnwrapsTheLibraryPage() {
        DriveThruMultiMessage<OwnedProduct> response = client.getOwnedProducts(ACCESS_TOKEN, "ignored", 1, PAGE_SIZE, 0);

        assertThat(response.getData()).extracting(OwnedProduct::getId).containsExactly(CORE_RULES_ID, SOURCEBOOK_ID);
        verify(getRequestedFor(urlPathEqualTo("/api/vBeta/order_products"))
                .withQueryParam("pageSize", equalTo(String.valueOf(PAGE_SIZE)))
                .withQueryParam("getChecksum", equalTo("0"))
                .withQueryParam("getFilters", equalTo("0")));
    }

    @Test
    void libraryProductsAreEmptyWhenUpstreamReturnsNoDocument() {
        stubFor(get(urlPathEqualTo("/api/vBeta/order_products")).atPriority(1)
                .withHeader("Authorization", equalTo("empty-library-token"))
                .willReturn(aResponse().withStatus(OK).withHeader("Content-Type", JSON_API)));

        assertThat(client.getLibraryProducts("empty-library-token", 1, PAGE_SIZE, 0)).isEmpty();
    }

    @Test
    void legacyPublisherEnvelopeCarriesThePublisherAttributes() {
        DriveThruMessage<Publisher> response = client.getPublisher(String.valueOf(PUBLISHER_ID));

        assertThat(response.getData()).hasValueSatisfying(
                publisher -> assertThat(publisher.getPublisherName()).isEqualTo("Fixture Publishing"));
    }

    @Test
    void legacyPublisherEnvelopeIsEmptyForMissingDocumentsOrAttributes() {
        stubFor(get(urlPathEqualTo(EMPTY_PATH))
                .willReturn(aResponse().withStatus(OK).withHeader("Content-Type", JSON_API)));
        stubFor(get(urlPathEqualTo("/api/vBeta/publishers/no-data"))
                .willReturn(aResponse().withStatus(OK).withHeader("Content-Type", JSON_API).withBody("{}")));

        assertThat(client.getPublisher("empty").getData()).isEmpty();
        assertThat(client.getPublisher("no-data").getData()).isEmpty();
    }

    @Test
    void legacyProductEnvelopeCarriesTheEnrichedProduct() {
        DriveThruMessage<Product> response = client.getProduct(String.valueOf(CORE_RULES_ID));

        assertThat(response.getData()).hasValueSatisfying(product -> {
            assertThat(product.getProductsId()).isEqualTo(CORE_RULES_ID);
            assertThat(product.getPublisherName()).isEqualTo("Fixture Publishing");
        });
    }

    @Test
    void legacyProductEnvelopeIsEmptyWhenUpstreamReturnsNoDocument() {
        stubFor(get(urlPathEqualTo("/api/vBeta/products/empty"))
                .willReturn(aResponse().withStatus(OK).withHeader("Content-Type", JSON_API)));

        assertThat(client.getProduct("empty").getData()).isEmpty();
    }
}
