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
import de.paladinsinn.drivethru.token.DrivethruToken;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.HttpServerErrorException;

import java.time.Duration;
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
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.ORDER_PRODUCT_ID;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.PUBLISHER_ID;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.REFRESH_TOKEN;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.ROTATED_REFRESH_TOKEN;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.SOURCEBOOK_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies the {@link DriveThruRPGClientConfig} proxy: wire protocol against WireMock (ADR-012),
 * credential-free metrics per operation and outcome, and runtime base-URL switching.
 */
@WireMockTest
class DriveThruRPGClientConfigTest {

    private static final int PAGE_SIZE = 2;
    private static final int OK = 200;
    private static final int UNAVAILABLE = 503;
    private static final String ALTERNATE_BASE_PATH = "/api/vGamma";
    private static final long CONNECT_TIMEOUT_SECONDS = 5L;
    private static final long READ_TIMEOUT_SECONDS = 30L;

    private SimpleMeterRegistry registry;
    private DriveThruProperties properties;
    private DriveThruRPGClient client;

    @BeforeEach
    void setUp(final WireMockRuntimeInfo wireMock) {
        registry = new SimpleMeterRegistry();
        properties = DriveThruWireMockFixtures.properties(wireMock);
        client = new DriveThruRPGClientConfig().driveThruRPGClient(properties, registry);
    }

    @AfterEach
    void tearDown() {
        registry.close();
    }

    @Test
    void defaultsToTheProductionEndpointAndConservativeTimeouts() {
        DriveThruProperties defaults = new DriveThruProperties();

        assertThat(defaults.getBaseUrl()).isEqualTo("https://api.drivethrurpg.com/api/vBeta");
        assertThat(defaults.getConnectTimeout()).isEqualTo(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS));
        assertThat(defaults.getReadTimeout()).isEqualTo(Duration.ofSeconds(READ_TIMEOUT_SECONDS));
    }

    @Test
    void proxiesEveryEndpointAndRecordsSuccessMetrics() {
        DrivethruToken token = client.authenticate(APPLICATION_KEY, Map.of());
        DrivethruToken refreshed = client.refreshSession("refreshToken=" + REFRESH_TOKEN, Map.of());
        var library = client.getOrderProducts(ACCESS_TOKEN, 1, PAGE_SIZE, 0, 0, 0);
        OwnedProduct orderProduct = client.getOrderProduct(ACCESS_TOKEN, ORDER_PRODUCT_ID).getAttributes().orElseThrow();
        Publisher publisher = client.getPublisherDocument(String.valueOf(PUBLISHER_ID)).getAttributes().orElseThrow();
        Product product = client.getProductDocument(String.valueOf(CORE_RULES_ID)).getAttributes().orElseThrow();

        assertThat(token.getAccessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(refreshed.getRefreshToken()).isEqualTo(ROTATED_REFRESH_TOKEN);
        assertThat(library.getAttributesList()).extracting(OwnedProduct::getId).containsExactly(CORE_RULES_ID, SOURCEBOOK_ID);
        assertThat(library.getLinks().hasNext()).isTrue();
        assertThat(library.getMeta().getItemsPerPage()).isEqualTo(PAGE_SIZE);
        assertThat(orderProduct.getOrderProductId()).isEqualTo(ORDER_PRODUCT_ID);
        assertThat(publisher.getPublisherName()).isEqualTo("Fixture Publishing");
        assertThat(product.getProductsId()).isEqualTo(CORE_RULES_ID);
        for (String operation : new String[] {
            "token-exchange", "token-refresh", "library-page", "order-product", "publisher", "product"}) {
            assertMetrics(registry, operation, "success", 1);
        }
        verify(getRequestedFor(urlPathEqualTo("/api/vBeta/order_products/" + ORDER_PRODUCT_ID))
                .withHeader("Authorization", equalTo(ACCESS_TOKEN)));
    }

    @Test
    void recordsErrorOutcomesAndRethrowsUpstreamFailures() {
        stubFor(get(urlPathEqualTo("/api/vBeta/products/503")).willReturn(aResponse().withStatus(UNAVAILABLE)));

        assertThatThrownBy(() -> client.getProductDocument("503")).isInstanceOf(HttpServerErrorException.class);

        assertMetrics(registry, "product", "error", 1);
        assertThat(registry.find(DriveThruRPGClientConfig.REQUEST_COUNT).tag("outcome", "success").counter()).isNull();
    }

    @Test
    void switchesToANewBaseUrlAtRuntimeAndReusesTheRebuiltDelegate(final WireMockRuntimeInfo wireMock) {
        stubFor(get(urlPathEqualTo(ALTERNATE_BASE_PATH + "/publishers/" + PUBLISHER_ID))
                .willReturn(aResponse().withStatus(OK).withHeader("Content-Type", DriveThruWireMockFixtures.JSON_API)
                        .withBody("{\"data\":{\"attributes\":{\"publisherId\":9100,\"name\":\"Gamma Publishing\"}}}")));

        assertThat(client.getPublisherDocument(String.valueOf(PUBLISHER_ID)).getAttributes().orElseThrow().getPublisherName())
                .isEqualTo("Fixture Publishing");
        properties.setBaseUrl(wireMock.getHttpBaseUrl() + ALTERNATE_BASE_PATH);
        assertThat(client.getPublisherDocument(String.valueOf(PUBLISHER_ID)).getAttributes().orElseThrow().getPublisherName())
                .isEqualTo("Gamma Publishing");
        assertThat(client.getPublisherDocument(String.valueOf(PUBLISHER_ID)).getAttributes().orElseThrow().getPublisherName())
                .isEqualTo("Gamma Publishing");

        verify(1, getRequestedFor(urlPathEqualTo("/api/vBeta/publishers/" + PUBLISHER_ID)));
        verify(2, getRequestedFor(urlPathEqualTo(ALTERNATE_BASE_PATH + "/publishers/" + PUBLISHER_ID)));
    }

    @Test
    void compatibilityFactoryRecordsMetricsInTheGlobalRegistry(final WireMockRuntimeInfo wireMock) {
        SimpleMeterRegistry global = new SimpleMeterRegistry();
        Metrics.addRegistry(global);
        try {
            DriveThruRPGClient standalone = new DriveThruRPGClientConfig()
                    .driveThruRPGClient(DriveThruWireMockFixtures.properties(wireMock));

            assertThat(standalone.authenticate(APPLICATION_KEY).getAccessToken()).isEqualTo(ACCESS_TOKEN);

            assertMetrics(global, "token-exchange", "success", 1);
            verify(postRequestedFor(urlPathEqualTo("/api/vBeta/auth_key")).withRequestBody(equalToJson("{}")));
        } finally {
            Metrics.removeRegistry(global);
            global.close();
        }
    }

    private static void assertMetrics(
            final MeterRegistry meterRegistry, final String operation, final String outcome, final long count) {
        Counter counter = meterRegistry.find(DriveThruRPGClientConfig.REQUEST_COUNT)
                .tags("operation", operation, "outcome", outcome)
                .counter();
        Timer timer = meterRegistry.find(DriveThruRPGClientConfig.REQUEST_DURATION)
                .tags("operation", operation, "outcome", outcome)
                .timer();
        assertThat(counter).as("counter for %s/%s", operation, outcome).isNotNull();
        assertThat(counter.count()).isEqualTo((double) count);
        assertThat(timer).as("timer for %s/%s", operation, outcome).isNotNull();
        assertThat(timer.count()).isEqualTo(count);
    }
}
