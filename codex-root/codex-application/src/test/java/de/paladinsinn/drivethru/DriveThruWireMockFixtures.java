/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import de.paladinsinn.drivethru.client.DriveThruProperties;
import de.paladinsinn.drivethru.client.DriveThruRPGClient;
import de.paladinsinn.drivethru.client.DriveThruRPGClientConfig;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.web.client.RestClient;

/**
 * Shared identifiers of the declarative WireMock stubs under
 * {@code src/test/resources/mappings/drivethru-application} and a factory for a client wired
 * against the running WireMock server (ADR-012).
 */
public final class DriveThruWireMockFixtures {

    /** Base path of the DriveThruRPG vBeta API on the WireMock server. */
    public static final String API_BASE_PATH = "/api/vBeta";
    /** JSON:API media type served by DriveThruRPG resource endpoints. */
    public static final String JSON_API = "application/vnd.api+json";
    /** Application key accepted by {@code token-valid.json}. */
    public static final String APPLICATION_KEY = "0a1b2c3d4e5f60718293a4b5c6d7e8f901234567";
    /** Access token issued by {@code token-valid.json} and {@code token-refresh.json}. */
    public static final String ACCESS_TOKEN = "app-wiremock-access-token";
    /** Refresh token issued by {@code token-valid.json} and accepted by {@code token-refresh.json}. */
    public static final String REFRESH_TOKEN = "app-wiremock-refresh-token";
    /** Rotated refresh token issued by {@code token-refresh.json}. */
    public static final String ROTATED_REFRESH_TOKEN = "app-wiremock-rotated-refresh-token";
    /** Refresh token expiry issued by {@code token-valid.json}. */
    public static final long REFRESH_TOKEN_TTL = 4_102_444_800L;
    /** Refresh token expiry issued by {@code token-refresh.json}. */
    public static final long ROTATED_REFRESH_TOKEN_TTL = 4_102_448_400L;
    /** Customer id contained in the library fixture pages. */
    public static final String CUSTOMER_ID = "777001";
    /** First library product id. */
    public static final int CORE_RULES_ID = 910_001;
    /** Second library product id. */
    public static final int SOURCEBOOK_ID = 910_002;
    /** Third library product id. */
    public static final int ADVENTURE_ID = 910_003;
    /** Catalog publisher id of the product fixture. */
    public static final int PUBLISHER_ID = 9_100;
    /** Order product id served by {@code order-product-170900001.json}. */
    public static final long ORDER_PRODUCT_ID = 170_900_001L;

    private DriveThruWireMockFixtures() {
    }

    /**
     * Creates the production client proxy pointing at the WireMock server.
     *
     * @param wireMock runtime info of the running WireMock server
     * @param registry meter registry receiving client metrics
     * @return client proxy
     */
    public static DriveThruRPGClient client(final WireMockRuntimeInfo wireMock, final MeterRegistry registry) {
        return new DriveThruRPGClientConfig().driveThruRPGClient(properties(wireMock), registry, RestClient.builder());
    }

    /**
     * Creates client properties pointing at the WireMock server.
     *
     * @param wireMock runtime info of the running WireMock server
     * @return client properties
     */
    public static DriveThruProperties properties(final WireMockRuntimeInfo wireMock) {
        DriveThruProperties properties = new DriveThruProperties();
        properties.setBaseUrl(wireMock.getHttpBaseUrl() + API_BASE_PATH);
        return properties;
    }
}
