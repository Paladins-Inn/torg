/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.github.tomakehurst.wiremock.matching.RequestPatternBuilder;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import de.paladinsinn.drivethru.client.DriveThruRPGClient;
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies the retries of library pages declared with {@code @Retryable} on the {@link DriveThruRPGClient} bean and the
 * fail-safe of the library load: a page DriveThruRPG still does not deliver counts as empty, the snapshot is
 * incomplete and stays out of the library cache (ADR-012, ADR-023 amendment 2026-12-15).
 */
@WireMockTest
class DriveThruLibraryPageRetryTest {

    private static final String LIBRARY_PATH = "/api/vBeta/order_products";
    private static final String PUBLISHER_PATH = "/api/vBeta/publishers/9100";
    private static final String SCENARIO = "page 2";
    private static final String SECOND_ATTEMPT = "second attempt";
    private static final String THIRD_ATTEMPT = "third attempt";
    private static final int READ_TIMEOUT_MILLIS = 300;
    private static final int SLOWER_THAN_THE_READ_TIMEOUT_MILLIS = 900;
    /** Lower than the fixture mappings (default priority 5), so pages 1 and 2 keep their fixtures. */
    private static final int BEHIND_THE_END_PRIORITY = 9;

    private ApplicationContextRunner runner;

    @BeforeEach
    void setUp(final WireMockRuntimeInfo wireMock) {
        runner = new ApplicationContextRunner()
                .withUserConfiguration(DriveThruRPGConfigurationTest.DriveThruTestApplication.class)
                .withBean(MeterRegistry.class, SimpleMeterRegistry::new)
                .withBean(RestClient.Builder.class, RestClient::builder)
                .withPropertyValues(
                        "drivethru.base-url=" + wireMock.getHttpBaseUrl() + API_BASE_PATH,
                        "drivethru.read-timeout=" + READ_TIMEOUT_MILLIS + "ms",
                        "drivethru.library.load.page-retry-delay=10ms");
        // DriveThruRPG answers pages behind the end of the library with an empty page (the speculative requests).
        stubFor(get(urlPathEqualTo(LIBRARY_PATH)).atPriority(BEHIND_THE_END_PRIORITY)
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", JSON_API)
                        .withBody("{\"links\":{},\"meta\":{\"itemsPerPage\":2},\"data\":[]}")));
    }

    @Test
    void retriesAnUnavailablePageTwiceAndLoadsTheCompleteLibrary() {
        stubPage2(1, Scenario.STARTED, aResponse().withStatus(503), SECOND_ATTEMPT);
        stubPage2(1, SECOND_ATTEMPT, aResponse().withStatus(502), THIRD_ATTEMPT);
        stubPage2(1, THIRD_ATTEMPT, page2(), THIRD_ATTEMPT);

        runner.run(context -> {
            assertThat(AopUtils.isAopProxy(context.getBean(DriveThruRPGClient.class))).isTrue();
            DriveThruLibraryCacheService cacheService = context.getBean(DriveThruLibraryCacheService.class);
            ApiKeyFingerprint fingerprint = ApiKeyFingerprint.of(APPLICATION_KEY);

            DriveThruLibrarySnapshot snapshot = cacheService.loadLibrary(fingerprint, token(context));

            assertThat(snapshot.productIds()).containsExactly(CORE_RULES_ID, SOURCEBOOK_ID, ADVENTURE_ID);
            assertThat(snapshot.complete()).isTrue();
            assertThat(cacheService.findCachedLibrary(fingerprint)).contains(snapshot);
            verify(3, page2Requests());
            assertThat(context.getBean(MeterRegistry.class).get("drivethru.http.client.requests")
                    .tag("operation", "library-page").tag("outcome", "error").counter().count()).isEqualTo(2.0);
        });
    }

    @Test
    void retriesAPageThatExceedsTheReadTimeout() {
        stubPage2(1, Scenario.STARTED, page2().withFixedDelay(SLOWER_THAN_THE_READ_TIMEOUT_MILLIS), SECOND_ATTEMPT);
        stubPage2(1, SECOND_ATTEMPT, page2(), SECOND_ATTEMPT);

        runner.run(context -> {
            DriveThruLibrarySnapshot snapshot = context.getBean(DriveThruRPGService.class)
                    .streamOwnedProductBatches(token(context), batch -> { });

            assertThat(snapshot.productIds()).containsExactly(CORE_RULES_ID, SOURCEBOOK_ID, ADVENTURE_ID);
            assertThat(snapshot.complete()).isTrue();
            verify(2, page2Requests());
        });
    }

    @Test
    void retriesAPageAnsweredWithTooManyRequests() {
        stubPage2(1, Scenario.STARTED, aResponse().withStatus(429), SECOND_ATTEMPT);
        stubPage2(1, SECOND_ATTEMPT, page2(), SECOND_ATTEMPT);

        runner.run(context -> {
            DriveThruLibrarySnapshot snapshot = context.getBean(DriveThruRPGService.class)
                    .streamOwnedProductBatches(token(context), batch -> { });

            assertThat(snapshot.complete()).isTrue();
            verify(2, page2Requests());
        });
    }

    @Test
    void skipsAPageThatStaysUnavailableAndKeepsTheIncompleteLibraryOutOfTheCache() {
        stubPage2(1, Scenario.STARTED, aResponse().withStatus(503), Scenario.STARTED);

        runner.run(context -> {
            DriveThruLibraryCacheService cacheService = context.getBean(DriveThruLibraryCacheService.class);
            ApiKeyFingerprint fingerprint = ApiKeyFingerprint.of(APPLICATION_KEY);
            DrivethruToken token = token(context);

            DriveThruLibrarySnapshot loaded = cacheService.loadLibrary(fingerprint, token);
            DriveThruLibrarySnapshot reloaded = cacheService.reloadLibraryStreaming(fingerprint, token, batch -> { });

            assertThat(loaded.productIds()).containsExactly(CORE_RULES_ID, SOURCEBOOK_ID);
            assertThat(loaded.complete()).isFalse();
            assertThat(reloaded.complete()).isFalse();
            assertThat(cacheService.findCachedLibrary(fingerprint)).isEmpty();
            // Two loads, each with the initial attempt and two retries.
            verify(6, page2Requests());
        });
    }

    @Test
    void doesNotRetryAClientErrorButSkipsThePage() {
        stubPage2(1, Scenario.STARTED, aResponse().withStatus(404), Scenario.STARTED);

        runner.run(context -> {
            DriveThruLibrarySnapshot snapshot = context.getBean(DriveThruRPGService.class)
                    .streamOwnedProductBatches(token(context), batch -> { });

            assertThat(snapshot.complete()).isFalse();
            verify(1, page2Requests());
        });
    }

    @Test
    void followsTheConfiguredNumberOfRetries() {
        stubPage2(1, Scenario.STARTED, aResponse().withStatus(503), Scenario.STARTED);

        runner.withPropertyValues("drivethru.library.load.page-retries=0").run(context -> {
            DriveThruLibrarySnapshot snapshot = context.getBean(DriveThruRPGService.class)
                    .streamOwnedProductBatches(token(context), batch -> { });

            assertThat(snapshot.complete()).isFalse();
            verify(1, page2Requests());
        });
    }

    @Test
    void retriesOnlyLibraryPages() {
        stubFor(get(urlPathEqualTo(PUBLISHER_PATH)).atPriority(1).willReturn(aResponse().withStatus(503)));

        runner.run(context -> {
            DriveThruRPGClient client = context.getBean(DriveThruRPGClient.class);

            assertThatThrownBy(() -> client.getPublisherDocument(String.valueOf(PUBLISHER_ID)))
                    .isInstanceOf(HttpServerErrorException.class);
            verify(1, getRequestedFor(urlPathEqualTo(PUBLISHER_PATH)));
        });
    }

    private static DrivethruToken token(final ApplicationContext context) throws NoValidTokenException {
        return context.getBean(DriveThruRPGService.class).getToken(APPLICATION_KEY).sessionCopy();
    }

    private static void stubPage2(
            final int priority, final String state, final ResponseDefinitionBuilder response, final String nextState) {
        stubFor(get(urlPathEqualTo(LIBRARY_PATH)).atPriority(priority)
                .withQueryParam("page", equalTo("2"))
                .inScenario(SCENARIO)
                .whenScenarioStateIs(state)
                .willSetStateTo(nextState)
                .willReturn(response));
    }

    private static ResponseDefinitionBuilder page2() {
        return aResponse().withStatus(200).withHeader("Content-Type", JSON_API)
                .withBodyFile("drivethru-application/library-page2.json");
    }

    private static RequestPatternBuilder page2Requests() {
        return getRequestedFor(urlPathEqualTo(LIBRARY_PATH)).withQueryParam("page", equalTo("2"));
    }
}
