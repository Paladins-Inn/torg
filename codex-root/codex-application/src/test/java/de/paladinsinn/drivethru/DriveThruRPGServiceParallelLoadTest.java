/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.drivethru;

import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import de.paladinsinn.drivethru.client.DriveThruRPGClient;
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationServiceException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Parallel library page loading of {@link DriveThruRPGService} (ADR-023): sliding window,
 * in-order consumption, speculative pages behind the end, token renewal and the publisher filter.
 */
@WireMockTest
class DriveThruRPGServiceParallelLoadTest {

    private static final String LIBRARY_PATH = "/api/vBeta/order_products";
    private static final String REFRESH_PATH = "/api/vBeta/auth/refresh";
    private static final String TOKEN = "parallel-wiremock-token";
    private static final int PARALLEL = 5;
    private static final int ULISSES = 3444;
    private static final int OTHER_PUBLISHER = 12407;
    private static final int THIRD_PUBLISHER = 555;
    private static final int SLOW_MILLIS = 400;
    private static final long SOON_SECONDS = 60L;
    private static final long LATER_SECONDS = 3_600L;

    private ExecutorService executor;
    private SimpleMeterRegistry meterRegistry;
    private WireMockRuntimeInfo wireMock;

    @BeforeEach
    void setUp(final WireMockRuntimeInfo runtimeInfo) {
        executor = Executors.newFixedThreadPool(PARALLEL);
        meterRegistry = new SimpleMeterRegistry();
        wireMock = runtimeInfo;
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        // A run that ends early leaves speculative page requests in flight; they must not reach the next test's journal.
        executor.shutdown();
        assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
    }

    @Test
    void loadsPagesInParallelButDeliversBatchesInPageOrder() throws Exception {
        // Page 2 is slow, so pages 3-5 finish first; delivery must still be 1, 2, 3, 4, 5.
        stubPage(TOKEN, 1, true, 0, ULISSES, 1, 2);
        stubPage(TOKEN, 2, true, SLOW_MILLIS, ULISSES, 3, 4);
        stubPage(TOKEN, 3, true, 0, ULISSES, 5, 6);
        stubPage(TOKEN, 4, true, 0, ULISSES, 7, 2);
        stubPage(TOKEN, 5, false, 0, ULISSES, 8);
        List<DriveThruLibraryBatch> batches = new ArrayList<>();

        DriveThruLibrarySnapshot snapshot = service(PARALLEL, List.of())
                .streamOwnedProductBatches(token(TOKEN), batches::add);

        assertThat(batches).extracting(DriveThruLibraryBatch::pageNumber).containsExactly(1, 2, 3, 4, 5);
        assertThat(snapshot.productIds()).containsExactly(1, 2, 3, 4, 5, 6, 7, 8);
        assertThat(snapshot.customerId()).isEqualTo(CUSTOMER_ID);
        // Page 1 alone with the default size, later pages with meta.itemsPerPage and speculatively behind the end.
        verify(getRequestedFor(urlPathEqualTo(LIBRARY_PATH))
                .withQueryParam("page", equalTo("1")).withQueryParam("pageSize", equalTo("50")));
        verify(getRequestedFor(urlPathEqualTo(LIBRARY_PATH))
                .withQueryParam("page", equalTo("3")).withQueryParam("pageSize", equalTo("2")));
        verify(getRequestedFor(urlPathEqualTo(LIBRARY_PATH)).withQueryParam("page", equalTo("6")));
    }

    @Test
    void ignoresFailuresOfSpeculativePagesBehindTheEnd() throws Exception {
        stubPage(TOKEN, 1, true, 0, ULISSES, 1);
        stubPage(TOKEN, 2, false, 0, ULISSES, 2);
        stubFor(get(urlPathEqualTo(LIBRARY_PATH)).atPriority(1)
                .withHeader("Authorization", equalTo(TOKEN))
                .withQueryParam("page", equalTo("3"))
                .willReturn(aResponse().withStatus(503)));

        DriveThruLibrarySnapshot snapshot = service(PARALLEL, List.of())
                .streamOwnedProductBatches(token(TOKEN), batch -> { });

        assertThat(snapshot.productIds()).containsExactly(1, 2);
        // The run returns without waiting for the speculative pages behind the end, so the request for page 3 may
        // still be in flight. It was submitted before page 2 was consumed; once the executor is idle, it is journaled.
        awaitSpeculativeRequests();
        verify(getRequestedFor(urlPathEqualTo(LIBRARY_PATH)).withQueryParam("page", equalTo("3")));
    }

    @Test
    void reportsACompleteLibraryWhenEveryPageArrives() throws Exception {
        stubPage(TOKEN, 1, true, 0, ULISSES, 1);
        stubPage(TOKEN, 2, false, 0, ULISSES, 2);

        DriveThruLibrarySnapshot snapshot = service(PARALLEL, List.of())
                .streamOwnedProductBatches(token(TOKEN), batch -> { });

        assertThat(snapshot.productIds()).containsExactly(1, 2);
        assertThat(snapshot.complete()).isTrue();
    }

    @Test
    void skipsAPageBeforeTheEndThatIsNotDeliveredAndReportsTheLibraryIncomplete() throws Exception {
        // ADR-023: an undelivered page no longer aborts the run; it counts as empty.
        stubPage(TOKEN, 1, true, 0, ULISSES, 1);
        stubPage(TOKEN, 2, true, 0, ULISSES, 2);
        stubUnavailablePage(3);
        stubPage(TOKEN, 4, false, 0, ULISSES, 4);
        List<DriveThruLibraryBatch> batches = new ArrayList<>();

        DriveThruLibrarySnapshot snapshot = service(PARALLEL, List.of())
                .streamOwnedProductBatches(token(TOKEN), batches::add);

        assertThat(batches).extracting(DriveThruLibraryBatch::pageNumber).containsExactly(1, 2, 4);
        assertThat(snapshot.productIds()).containsExactly(1, 2, 4);
        assertThat(snapshot.complete()).isFalse();
    }

    @Test
    void skipsAnUndeliveredFirstPageAndLoadsTheRest() throws Exception {
        stubUnavailablePage(1);
        stubPage(TOKEN, 2, false, 0, ULISSES, 2);

        DriveThruLibrarySnapshot snapshot = service(PARALLEL, List.of())
                .streamOwnedProductBatches(token(TOKEN), batch -> { });

        assertThat(snapshot.productIds()).containsExactly(2);
        assertThat(snapshot.complete()).isFalse();
    }

    @Test
    void endsTheRunWhenThreePagesInARowAreNotDelivered() {
        stubPage(TOKEN, 1, true, 0, ULISSES, 1);
        stubUnavailablePage(2);
        stubUnavailablePage(3);
        stubUnavailablePage(4);
        stubPage(TOKEN, 5, false, 0, ULISSES, 5);
        List<DriveThruLibraryBatch> batches = new ArrayList<>();

        assertThatThrownBy(() -> service(PARALLEL, List.of()).streamOwnedProductBatches(token(TOKEN), batches::add))
                .isInstanceOf(AuthenticationServiceException.class)
                .hasMessage("DriveThruRPG library service unavailable.");
        assertThat(batches).extracting(DriveThruLibraryBatch::pageNumber).containsExactly(1);
    }

    @Test
    void countsUndeliveredPagesInARowOnlyUntilTheNextDeliveredPage() throws Exception {
        stubPage(TOKEN, 1, true, 0, ULISSES, 1);
        stubUnavailablePage(2);
        stubUnavailablePage(3);
        stubPage(TOKEN, 4, true, 0, ULISSES, 4);
        stubUnavailablePage(5);
        stubUnavailablePage(6);
        stubPage(TOKEN, 7, false, 0, ULISSES, 7);

        DriveThruLibrarySnapshot snapshot = service(PARALLEL, List.of())
                .streamOwnedProductBatches(token(TOKEN), batch -> { });

        assertThat(snapshot.productIds()).containsExactly(1, 4, 7);
        assertThat(snapshot.complete()).isFalse();
    }

    @Test
    void stillAbortsWhenADeliveredPageIsUnusable() {
        stubPage(TOKEN, 1, true, 0, ULISSES, 1);
        stubFor(get(urlPathEqualTo(LIBRARY_PATH)).atPriority(1)
                .withHeader("Authorization", equalTo(TOKEN))
                .withQueryParam("page", equalTo("2"))
                .willReturn(library("{\"meta\":{\"itemsPerPage\":2}}")));
        stubPage(TOKEN, 3, false, 0, ULISSES, 3);

        assertThatThrownBy(() -> service(PARALLEL, List.of()).streamOwnedProductBatches(token(TOKEN), batch -> { }))
                .isInstanceOf(AuthenticationServiceException.class)
                .hasMessage("Invalid DriveThruRPG library response.");
    }

    @Test
    void renewsTheTokenOnceWhenAPageIsUnauthorizedAndRetriesTheAffectedPages() throws Exception {
        String stale = "parallel-wiremock-stale-token";
        stubPage(stale, 1, true, 0, ULISSES, 1);
        stubPage(stale, 2, true, 0, ULISSES, 2);
        stubFor(get(urlPathEqualTo(LIBRARY_PATH)).atPriority(2)
                .withHeader("Authorization", equalTo(stale))
                .willReturn(aResponse().withStatus(401)));
        stubPage(ACCESS_TOKEN, 3, true, 0, ULISSES, 3);
        stubPage(ACCESS_TOKEN, 4, false, 0, ULISSES, 4);
        DrivethruToken token = token(stale);
        List<DriveThruLibraryBatch> batches = new ArrayList<>();

        DriveThruLibrarySnapshot snapshot = service(PARALLEL, List.of()).streamOwnedProductBatches(token, batches::add);

        assertThat(batches).extracting(DriveThruLibraryBatch::pageNumber).containsExactly(1, 2, 3, 4);
        assertThat(snapshot.productIds()).containsExactly(1, 2, 3, 4);
        assertThat(token.getAccessToken()).isEqualTo(ACCESS_TOKEN);
        verify(1, postRequestedFor(urlPathEqualTo(REFRESH_PATH)));
    }

    @Test
    void failsWhenPagesStayUnauthorizedAfterTheRenewal() {
        String stale = "parallel-wiremock-stale-token";
        stubPage(stale, 1, true, 0, ULISSES, 1);
        stubFor(get(urlPathEqualTo(LIBRARY_PATH)).atPriority(2)
                .withHeader("Authorization", equalTo(stale))
                .willReturn(aResponse().withStatus(401)));
        stubFor(get(urlPathEqualTo(LIBRARY_PATH)).atPriority(1)
                .withHeader("Authorization", equalTo(ACCESS_TOKEN))
                .willReturn(aResponse().withStatus(401)));

        assertThatThrownBy(() -> service(PARALLEL, List.of()).streamOwnedProductBatches(token(stale), batch -> { }))
                .isInstanceOf(NoValidTokenException.class);
        verify(1, postRequestedFor(urlPathEqualTo(REFRESH_PATH)));
    }

    @Test
    void keepsOnlyItemsOfTheConfiguredPublishers() throws Exception {
        stubFor(get(urlPathEqualTo(LIBRARY_PATH)).atPriority(1)
                .withHeader("Authorization", equalTo(TOKEN))
                .withQueryParam("page", equalTo("1"))
                .willReturn(library(page(1, false,
                        item(1, ULISSES), item(2, OTHER_PUBLISHER), item(3, THIRD_PUBLISHER), item(4, null)))));
        List<DriveThruLibraryBatch> batches = new ArrayList<>();

        DriveThruLibrarySnapshot snapshot = service(PARALLEL, Arrays.asList(ULISSES, OTHER_PUBLISHER, null))
                .streamOwnedProductBatches(token(TOKEN), batches::add);

        assertThat(snapshot.productIds()).containsExactly(1, 2);
        assertThat(batches).singleElement().extracting(DriveThruLibraryBatch::productIds).isEqualTo(List.of(1, 2));
    }

    @Test
    void dropsAPageWhoseItemsAreAllFilteredButKeepsTheCustomerId() throws Exception {
        stubPage(TOKEN, 1, false, 0, OTHER_PUBLISHER, 1, 2);
        List<DriveThruLibraryBatch> batches = new ArrayList<>();

        DriveThruLibrarySnapshot snapshot = service(PARALLEL, List.of(ULISSES))
                .streamOwnedProductBatches(token(TOKEN), batches::add);

        assertThat(batches).isEmpty();
        assertThat(snapshot.productIds()).isEmpty();
        assertThat(snapshot.customerId()).isEqualTo(CUSTOMER_ID);
    }

    @Test
    void renewsAnAccessTokenThatExpiresSoonBeforeTheFirstPage() throws Exception {
        DrivethruToken token = token(jwt(Instant.now().plusSeconds(SOON_SECONDS)));

        DriveThruLibrarySnapshot snapshot = service(PARALLEL, null).streamOwnedProductBatches(token, batch -> { });

        assertThat(token.getAccessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(snapshot.productIds()).isNotEmpty();
        verify(1, postRequestedFor(urlPathEqualTo(REFRESH_PATH)));
    }

    @Test
    void keepsAFreshAccessToken() throws Exception {
        String fresh = jwt(Instant.now().plusSeconds(LATER_SECONDS));
        stubPage(fresh, 1, false, 0, ULISSES, 1);

        DriveThruLibrarySnapshot snapshot = service(PARALLEL, List.of())
                .streamOwnedProductBatches(token(fresh), batch -> { });

        assertThat(snapshot.productIds()).containsExactly(1);
        verify(0, postRequestedFor(urlPathEqualTo(REFRESH_PATH)));
    }

    @Test
    void continuesWithTheCurrentTokenWhenTheEarlyRenewalIsImpossible() throws Exception {
        String expiring = jwt(Instant.now().plusSeconds(SOON_SECONDS));
        stubPage(expiring, 1, false, 0, ULISSES, 1);
        DrivethruToken token = new DrivethruToken();
        token.setAccessToken(expiring);

        DriveThruLibrarySnapshot snapshot = service(PARALLEL, List.of()).streamOwnedProductBatches(token, batch -> { });

        assertThat(snapshot.productIds()).containsExactly(1);
        assertThat(token.getAccessToken()).isEqualTo(expiring);
    }

    @Test
    void usesTheConfiguredPropertiesAndTreatsNonPositiveParallelismAsSequential() throws Exception {
        stubPage(TOKEN, 1, true, 0, ULISSES, 1);
        stubPage(TOKEN, 2, false, 0, ULISSES, 2);
        DriveThruLibraryLoadConfig.DriveThruLibraryLoadProperties properties =
                new DriveThruLibraryLoadConfig.DriveThruLibraryLoadProperties();
        properties.setParallelRequests(0);
        properties.setPublisherIds(List.of(ULISSES));

        DriveThruLibrarySnapshot snapshot = new DriveThruRPGService(client(), properties, executor)
                .streamOwnedProductBatches(token(TOKEN), batch -> { });

        assertThat(snapshot.productIds()).containsExactly(1, 2);
        verify(0, getRequestedFor(urlPathEqualTo(LIBRARY_PATH)).withQueryParam("page", equalTo("3")));
    }

    private void awaitSpeculativeRequests() throws InterruptedException {
        executor.shutdown();
        assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
    }

    private DriveThruRPGService service(final int parallel, final List<Integer> publisherIds) {
        return new DriveThruRPGService(client(), parallel, publisherIds, executor);
    }

    private DriveThruRPGClient client() {
        return DriveThruWireMockFixtures.client(wireMock, meterRegistry);
    }

    private static DrivethruToken token(final String accessToken) {
        DrivethruToken token = new DrivethruToken();
        token.setAccessToken(accessToken);
        token.setRefreshToken(REFRESH_TOKEN);
        token.setRefreshTokenTTL(REFRESH_TOKEN_TTL);
        return token;
    }

    private static String jwt(final Instant expiry) {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String header = encoder.encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String payload = encoder.encodeToString(
                ("{\"sub\":\"wiremock\",\"exp\":" + expiry.getEpochSecond() + "}").getBytes(StandardCharsets.UTF_8));
        return header + "." + payload + ".signature";
    }

    private static void stubPage(
            final String token, final int page, final boolean hasNext, final int delayMillis,
            final int publisherId, final int... productIds) {
        String[] items = Arrays.stream(productIds).mapToObj(id -> item(id, publisherId)).toArray(String[]::new);
        stubFor(get(urlPathEqualTo(LIBRARY_PATH)).atPriority(1)
                .withHeader("Authorization", equalTo(token))
                .withQueryParam("page", equalTo(String.valueOf(page)))
                .willReturn(library(page(page, hasNext, items)).withFixedDelay(delayMillis)));
    }

    private static void stubUnavailablePage(final int page) {
        stubFor(get(urlPathEqualTo(LIBRARY_PATH)).atPriority(1)
                .withHeader("Authorization", equalTo(TOKEN))
                .withQueryParam("page", equalTo(String.valueOf(page)))
                .willReturn(aResponse().withStatus(503)));
    }

    private static String page(final int page, final boolean hasNext, final String... items) {
        String links = hasNext ? "{\"next\":\"/api/vBeta/order_products?page=" + (page + 1) + "\"}" : "{}";
        return "{\"links\":" + links + ",\"meta\":{\"itemsPerPage\":2,\"currentPage\":" + page + "},\"data\":["
                + Arrays.stream(items).collect(Collectors.joining(",")) + "]}";
    }

    private static String item(final int productId, final Integer publisherId) {
        return "{\"type\":\"OrderProduct\",\"attributes\":{\"productId\":" + productId
                + ",\"royaltyPublisherId\":" + publisherId + ",\"customerId\":" + CUSTOMER_ID + "}}";
    }

    private static ResponseDefinitionBuilder library(final String body) {
        return aResponse().withStatus(200).withHeader("Content-Type", JSON_API).withBody(body);
    }
}
