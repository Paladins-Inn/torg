/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import de.paladinsinn.drivethru.products.OwnedProduct;
import de.paladinsinn.drivethru.products.Product;
import de.paladinsinn.drivethru.publishers.Publisher;
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.slf4j.event.KeyValuePair;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.ACCESS_TOKEN;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.ADVENTURE_ID;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.APPLICATION_KEY;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.CORE_RULES_ID;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.CUSTOMER_ID;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.JSON_API;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.PUBLISHER_ID;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.REFRESH_TOKEN;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.REFRESH_TOKEN_TTL;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.ROTATED_REFRESH_TOKEN;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.ROTATED_REFRESH_TOKEN_TTL;
import static de.paladinsinn.drivethru.DriveThruWireMockFixtures.SOURCEBOOK_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies {@link DriveThruRPGService} token handling, renewal, catalog lookups, and JSON:API library
 * pagination against declarative WireMock stubs of the DriveThruRPG vBeta API (ADR-012).
 */
@WireMockTest
class DriveThruRPGServiceTest {

    private static final String AUTH_KEY_PATH = "/api/vBeta/auth_key";
    private static final String REFRESH_PATH = "/api/vBeta/auth/refresh";
    private static final String LIBRARY_PATH = "/api/vBeta/order_products";
    private static final String STALE_TOKEN = "app-wiremock-stale-token";
    private static final String OTHER_KEY = "fedcba9876543210fedcba9876543210fedcba98";
    private static final String JSON = "application/json";
    private static final String CONTENT_TYPE = "Content-Type";
    private static final String AUTHORIZATION = "Authorization";
    private static final int OK = 200;
    private static final int UNAUTHORIZED = 401;
    private static final int FORBIDDEN = 403;
    private static final int NOT_FOUND = 404;
    private static final int UNAVAILABLE = 503;
    private static final int DEFAULT_PAGE_SIZE = 200;
    private static final int SMALL_PAGE_SIZE = 2;
    private static final int THIRD_PAGE = 3;
    private static final long EXPIRED_TTL = 1L;
    private static final int UNKNOWN_PRODUCT_ID = 919_999;
    private static final int FIRST_GENERATED_ID = 1;
    private static final String PRESET_CUSTOMER = "preset-customer";

    private DriveThruRPGService service;
    private SimpleMeterRegistry meterRegistry;
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private final Logger serviceLogger = (Logger) LoggerFactory.getLogger(DriveThruRPGService.class);
    private Level originalLevel;

    @BeforeEach
    void setUp(final WireMockRuntimeInfo wireMock) {
        meterRegistry = new SimpleMeterRegistry();
        service = new DriveThruRPGService(DriveThruWireMockFixtures.client(wireMock, meterRegistry));
        originalLevel = serviceLogger.getLevel();
        appender.start();
        serviceLogger.addAppender(appender);
        serviceLogger.setLevel(Level.DEBUG);
    }

    @AfterEach
    void tearDown() {
        serviceLogger.detachAppender(appender);
        serviceLogger.setLevel(originalLevel);
        appender.stop();
        meterRegistry.close();
    }

    // ---------------------------------------------------------------------------------------------
    // Token exchange
    // ---------------------------------------------------------------------------------------------

    @Test
    void exchangesTheApplicationKeyAndRemembersItOnTheIssuedToken() throws Exception {
        DrivethruToken token = service.getToken(APPLICATION_KEY);

        assertThat(token.getAccessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(token.getRefreshToken()).isEqualTo(REFRESH_TOKEN);
        assertThat(token.getRefreshTokenTTL()).isEqualTo(REFRESH_TOKEN_TTL);
        assertThat(token.getApplicationKey()).isEqualTo(APPLICATION_KEY);
        verify(1, postRequestedFor(urlPathEqualTo(AUTH_KEY_PATH))
                .withQueryParam("applicationKey", equalTo(APPLICATION_KEY)));
    }

    @Test
    void rejectsMissingOrBlankApplicationKeysWithoutCallingUpstream() {
        assertThatThrownBy(() -> service.getToken(null)).isInstanceOf(NoValidTokenException.class);
        assertThatThrownBy(() -> service.getToken("   ")).isInstanceOf(NoValidTokenException.class);

        verify(0, postRequestedFor(urlPathEqualTo(AUTH_KEY_PATH)));
    }

    @ParameterizedTest
    @ValueSource(ints = {UNAUTHORIZED, FORBIDDEN})
    void mapsRejectedApplicationKeysToNoValidToken(final int status) {
        stubAuthKey(OTHER_KEY, aResponseWithStatus(status));

        assertThatThrownBy(() -> service.getToken(OTHER_KEY)).isInstanceOf(NoValidTokenException.class);
    }

    @Test
    void mapsTokenServiceOutagesToAuthenticationServiceExceptionWithoutLoggingTheKey() {
        stubAuthKey(OTHER_KEY, aResponseWithStatus(UNAVAILABLE).withBody("upstream down for " + OTHER_KEY));

        assertThatThrownBy(() -> service.getToken(OTHER_KEY))
                .isInstanceOf(AuthenticationServiceException.class)
                .hasMessage("DriveThruRPG token service unavailable.");

        ILoggingEvent warning = singleWarning();
        assertThat(keyValues(warning)).containsEntry("statusCode", UNAVAILABLE)
                .containsEntry("upstream", "drivethrurpg");
        assertThat(upstreamFailure()).containsEntry("statusCode", UNAVAILABLE)
                .containsEntry("endpoint", "/auth_key")
                .doesNotContainKey("page");
        assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
                .noneMatch(message -> message.contains(OTHER_KEY));
    }

    @Test
    void mapsTransportFailuresOfTheTokenServiceToAuthenticationServiceException() {
        stubAuthKey(OTHER_KEY, aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER));

        assertThatThrownBy(() -> service.getToken(OTHER_KEY))
                .isInstanceOf(AuthenticationServiceException.class)
                .hasMessage("DriveThruRPG token service unavailable.");

        assertThat(keyValues(singleWarning())).containsEntry("statusCode", null)
                .containsEntry("causeClass", "java.net.SocketException");
        assertThat(upstreamFailure()).doesNotContainKey("statusCode").doesNotContainKey("responseBodyBytes");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "{}",
        "{\"token\":\"   \"}",
        "{\"token\":\"\",\"refreshToken\":\"  \"}",
        "{\"refreshToken\":\"refresh-without-access\"}"
    })
    void rejectsTokenResponsesWithoutUsableAccessToken(final String body) {
        stubAuthKey(OTHER_KEY, aResponse().withStatus(OK).withHeader(CONTENT_TYPE, JSON).withBody(body));

        assertThatThrownBy(() -> service.getToken(OTHER_KEY))
                .isInstanceOf(AuthenticationServiceException.class)
                .hasMessage("Invalid DriveThruRPG token response.");
    }

    // ---------------------------------------------------------------------------------------------
    // Catalog lookups
    // ---------------------------------------------------------------------------------------------

    @Test
    void readsCatalogProductsAndEnrichesThePublisherNameFromIncludedResources() {
        Product product = service.getProduct(String.valueOf(CORE_RULES_ID)).orElseThrow();

        assertThat(product.getProductsId()).isEqualTo(CORE_RULES_ID);
        assertThat(product.getProductsName()).isEqualTo("Application Fixture - Core Rules");
        assertThat(product.getPublisherId()).isEqualTo(PUBLISHER_ID);
        assertThat(product.getPublisherName()).isEqualTo("Fixture Publishing");
        assertThat(product.getCoverURL()).isEqualTo("https://api.drivethrurpg.com/images/9100/910001.jpg");
    }

    @Test
    void returnsEmptyForUnknownProducts() {
        stubFor(get(urlPathEqualTo("/api/vBeta/products/" + UNKNOWN_PRODUCT_ID))
                .willReturn(aResponseWithStatus(NOT_FOUND)));

        assertThat(service.getProduct(String.valueOf(UNKNOWN_PRODUCT_ID))).isEmpty();
    }

    @Test
    void readsPublishers() {
        Publisher publisher = service.getPublisher(String.valueOf(PUBLISHER_ID)).orElseThrow();

        assertThat(publisher.getPublisherId()).isEqualTo(PUBLISHER_ID);
        assertThat(publisher.getPublisherName()).isEqualTo("Fixture Publishing");
        assertThat(publisher.getSlug()).isEqualTo("fixture-publishing");
    }

    @Test
    void returnsEmptyForUnknownPublishersAndEmptyPublisherResponses() {
        stubFor(get(urlPathEqualTo("/api/vBeta/publishers/404")).willReturn(aResponseWithStatus(NOT_FOUND)));
        stubFor(get(urlPathEqualTo("/api/vBeta/publishers/204"))
                .willReturn(aResponse().withStatus(OK).withHeader(CONTENT_TYPE, JSON_API).withBody("")));

        assertThat(service.getPublisher("404")).isEmpty();
        assertThat(service.getPublisher("204")).isEmpty();
    }

    // ---------------------------------------------------------------------------------------------
    // Single library pages
    // ---------------------------------------------------------------------------------------------

    @Test
    void readsASingleLibraryPageForAnApplicationKey() throws Exception {
        List<OwnedProduct> products = service.getOwnedProducts(APPLICATION_KEY, 1, SMALL_PAGE_SIZE, 1);

        assertThat(products).extracting(OwnedProduct::getId).containsExactly(CORE_RULES_ID, SOURCEBOOK_ID);
        verify(getRequestedFor(urlPathEqualTo(LIBRARY_PATH))
                .withHeader(AUTHORIZATION, equalTo(ACCESS_TOKEN))
                .withQueryParam("page", equalTo("1"))
                .withQueryParam("pageSize", equalTo("2"))
                .withQueryParam("archived", equalTo("1"))
                .withQueryParam("getChecksum", equalTo("0"))
                .withQueryParam("getFilters", equalTo("0")));
    }

    @Test
    void renewsAnExpiredSessionViaTheRefreshCookieAndRetriesThePage() {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(UNAUTHORIZED));
        DrivethruToken token = token(STALE_TOKEN, REFRESH_TOKEN, REFRESH_TOKEN_TTL, null);

        List<OwnedProduct> products = service.getOwnedProducts(token, 1, DEFAULT_PAGE_SIZE, 0);

        assertThat(products).extracting(OwnedProduct::getId).containsExactly(CORE_RULES_ID, SOURCEBOOK_ID);
        assertThat(token.getAccessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(token.getRefreshToken()).isEqualTo(ROTATED_REFRESH_TOKEN);
        assertThat(token.getRefreshTokenTTL()).isEqualTo(ROTATED_REFRESH_TOKEN_TTL);
        verify(1, postRequestedFor(urlPathEqualTo(REFRESH_PATH)));
        verify(0, postRequestedFor(urlPathEqualTo(AUTH_KEY_PATH)));
    }

    @Test
    void renewsViaTheApplicationKeyWhenNoRefreshTokenIsAvailable() {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(UNAUTHORIZED));
        DrivethruToken token = token(STALE_TOKEN, null, null, APPLICATION_KEY);

        assertThat(service.getOwnedProducts(token, 1, DEFAULT_PAGE_SIZE, 0)).hasSize(SMALL_PAGE_SIZE);

        assertThat(token.getAccessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(token.getRefreshToken()).isEqualTo(REFRESH_TOKEN);
        assertThat(token.getRefreshTokenTTL()).isEqualTo(REFRESH_TOKEN_TTL);
        verify(0, postRequestedFor(urlPathEqualTo(REFRESH_PATH)));
        verify(1, postRequestedFor(urlPathEqualTo(AUTH_KEY_PATH)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"token\":\"app-wiremock-access-token\"}",
        "{\"token\":\"app-wiremock-access-token\",\"refreshToken\":\" \"}"})
    void keepsTheExistingRefreshMetadataWhenTheReplacementCarriesNone(final String body) {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(UNAUTHORIZED));
        stubAuthKey(OTHER_KEY, aResponse().withStatus(OK).withHeader(CONTENT_TYPE, JSON).withBody(body));
        DrivethruToken token = token(STALE_TOKEN, "  ", EXPIRED_TTL, OTHER_KEY);

        assertThat(service.getOwnedProducts(token, 1, DEFAULT_PAGE_SIZE, 0)).hasSize(SMALL_PAGE_SIZE);

        assertThat(token.getAccessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(token.getRefreshToken()).isEqualTo("  ");
        assertThat(token.getRefreshTokenTTL()).isEqualTo(EXPIRED_TTL);
    }

    @Test
    void skipsExpiredRefreshTokensAndFallsBackToTheApplicationKey() {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(UNAUTHORIZED));
        DrivethruToken token = token(STALE_TOKEN, REFRESH_TOKEN, EXPIRED_TTL, APPLICATION_KEY);

        assertThat(service.getOwnedProducts(token, 1, DEFAULT_PAGE_SIZE, 0)).hasSize(SMALL_PAGE_SIZE);

        verify(0, postRequestedFor(urlPathEqualTo(REFRESH_PATH)));
        verify(1, postRequestedFor(urlPathEqualTo(AUTH_KEY_PATH)));
        assertThat(token.getRefreshTokenTTL()).isEqualTo(REFRESH_TOKEN_TTL);
    }

    @ParameterizedTest
    @ValueSource(ints = {UNAUTHORIZED, FORBIDDEN})
    void fallsBackToTheApplicationKeyWhenTheRefreshCookieIsRejected(final int status) {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(UNAUTHORIZED));
        stubFor(post(urlPathEqualTo(REFRESH_PATH)).atPriority(1).willReturn(aResponseWithStatus(status)));
        DrivethruToken token = token(STALE_TOKEN, REFRESH_TOKEN, REFRESH_TOKEN_TTL, APPLICATION_KEY);

        assertThat(service.getOwnedProducts(token, 1, DEFAULT_PAGE_SIZE, 0)).hasSize(SMALL_PAGE_SIZE);

        verify(1, postRequestedFor(urlPathEqualTo(REFRESH_PATH)));
        verify(1, postRequestedFor(urlPathEqualTo(AUTH_KEY_PATH)));
        assertThat(token.getAccessToken()).isEqualTo(ACCESS_TOKEN);
    }

    @Test
    void propagatesRefreshServiceOutages() {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(UNAUTHORIZED));
        stubFor(post(urlPathEqualTo(REFRESH_PATH)).atPriority(1).willReturn(aResponseWithStatus(UNAVAILABLE)));
        DrivethruToken token = token(STALE_TOKEN, REFRESH_TOKEN, REFRESH_TOKEN_TTL, APPLICATION_KEY);

        assertThatThrownBy(() -> service.getOwnedProducts(token, 1, DEFAULT_PAGE_SIZE, 0))
                .isInstanceOf(AuthenticationServiceException.class)
                .hasMessage("DriveThruRPG token service unavailable.");
        verify(0, postRequestedFor(urlPathEqualTo(AUTH_KEY_PATH)));
        assertThat(token.getAccessToken()).isEqualTo(STALE_TOKEN);
    }

    @Test
    void rejectsRefreshResponsesWithoutAccessToken() {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(UNAUTHORIZED));
        stubFor(post(urlPathEqualTo(REFRESH_PATH)).atPriority(1)
                .willReturn(aResponse().withStatus(OK).withHeader(CONTENT_TYPE, JSON).withBody("{}")));
        DrivethruToken token = token(STALE_TOKEN, REFRESH_TOKEN, REFRESH_TOKEN_TTL, APPLICATION_KEY);

        assertThatThrownBy(() -> service.getOwnedProducts(token, 1, DEFAULT_PAGE_SIZE, 0))
                .isInstanceOf(AuthenticationServiceException.class)
                .hasMessage("Invalid DriveThruRPG token response.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void reportsBadCredentialsWhenAKeyFreeSessionCannotBeRenewed(final String applicationKey) {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(UNAUTHORIZED));
        DrivethruToken token = token(STALE_TOKEN, null, null, applicationKey.isEmpty() ? null : applicationKey);

        assertThatThrownBy(() -> service.getOwnedProducts(token, 1, DEFAULT_PAGE_SIZE, 0))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("DriveThruRPG session is no longer valid.");
        assertThat(reasons()).contains("refresh-only-unrenewable", "renewal-rejected");
        verify(0, postRequestedFor(urlPathEqualTo(AUTH_KEY_PATH)));
    }

    @Test
    void reportsBadCredentialsWhenTheRenewedSessionIsStillUnauthorized() {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(UNAUTHORIZED));
        stubLibrary("app-wiremock-still-stale", aResponseWithStatus(UNAUTHORIZED));
        stubAuthKey(OTHER_KEY, aResponse().withStatus(OK).withHeader(CONTENT_TYPE, JSON)
                .withBody("{\"token\":\"app-wiremock-still-stale\"}"));
        DrivethruToken token = token(STALE_TOKEN, null, null, OTHER_KEY);

        assertThatThrownBy(() -> service.getOwnedProducts(token, 1, DEFAULT_PAGE_SIZE, 0))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("DriveThruRPG session is no longer valid.");
        assertThat(reasons()).contains("renewal-exhausted");
        verify(2, getRequestedFor(urlPathEqualTo(LIBRARY_PATH)));
    }

    @Test
    void mapsForbiddenLibraryAccessToBadCredentials() {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(FORBIDDEN));

        assertThatThrownBy(() -> service.getOwnedProducts(token(STALE_TOKEN, null, null, null), 1, DEFAULT_PAGE_SIZE, 0))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("DriveThruRPG library access denied.");
        assertThat(upstreamFailure()).containsEntry("page", 1).containsEntry("statusCode", FORBIDDEN);
    }

    @Test
    void mapsLibraryOutagesToAuthenticationServiceException() {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(UNAVAILABLE));

        assertThatThrownBy(() -> service.getOwnedProducts(token(STALE_TOKEN, null, null, null), 1, DEFAULT_PAGE_SIZE, 0))
                .isInstanceOf(AuthenticationServiceException.class)
                .hasMessage("DriveThruRPG library service unavailable.");
        assertThat(keyValues(singleWarning())).containsEntry("statusCode", UNAVAILABLE);
    }

    @Test
    void mapsLibraryTransportFailuresToAuthenticationServiceException() {
        stubLibrary(STALE_TOKEN, aResponse().withFault(Fault.EMPTY_RESPONSE));

        assertThatThrownBy(() -> service.getOwnedProducts(token(STALE_TOKEN, null, null, null), 1, DEFAULT_PAGE_SIZE, 0))
                .isInstanceOf(AuthenticationServiceException.class)
                .hasMessage("DriveThruRPG library service unavailable.");
        assertThat(upstreamFailure()).containsEntry("page", 1).doesNotContainKey("statusCode");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{\"meta\":{\"itemsPerPage\":200}}"})
    void rejectsLibraryResponsesWithoutDataArray(final String body) {
        stubLibrary(STALE_TOKEN, aResponse().withStatus(OK).withHeader(CONTENT_TYPE, JSON_API).withBody(body));

        assertThatThrownBy(() -> service.getOwnedProducts(token(STALE_TOKEN, null, null, null), 1, DEFAULT_PAGE_SIZE, 0))
                .isInstanceOf(AuthenticationServiceException.class)
                .hasMessage("Invalid DriveThruRPG library response.");
        assertThat(reasons()).contains("missing-product-array");
    }

    // ---------------------------------------------------------------------------------------------
    // Streaming library pagination
    // ---------------------------------------------------------------------------------------------

    @Test
    void streamsAllPagesInOrderAndReturnsADeduplicatedSnapshot() throws Exception {
        DrivethruToken token = service.getToken(APPLICATION_KEY);
        List<DriveThruLibraryBatch> batches = new ArrayList<>();

        DriveThruLibrarySnapshot snapshot = service.streamOwnedProductBatches(token, batches::add);

        assertThat(batches).extracting(DriveThruLibraryBatch::pageNumber).containsExactly(1, 2);
        assertThat(batches.get(0).productIds()).containsExactly(CORE_RULES_ID, SOURCEBOOK_ID);
        assertThat(batches.get(1).productIds()).containsExactly(ADVENTURE_ID, CORE_RULES_ID);
        assertThat(batches).extracting(DriveThruLibraryBatch::customerId).containsOnly(CUSTOMER_ID);
        assertThat(snapshot.productIds()).containsExactly(CORE_RULES_ID, SOURCEBOOK_ID, ADVENTURE_ID);
        assertThat(snapshot.customerId()).isEqualTo(CUSTOMER_ID);
        assertThat(token.getCustomerId()).isEqualTo(CUSTOMER_ID);
        verify(getRequestedFor(urlPathEqualTo(LIBRARY_PATH))
                .withQueryParam("page", equalTo("1"))
                .withQueryParam("pageSize", equalTo("200"))
                .withQueryParam("archived", equalTo("0")));
        verify(getRequestedFor(urlPathEqualTo(LIBRARY_PATH))
                .withQueryParam("page", equalTo("2"))
                .withQueryParam("pageSize", equalTo("2")));
    }

    @Test
    void returnsAllOwnedProductIds() throws Exception {
        assertThat(service.getIdsOfOwnedProducts(service.getToken(APPLICATION_KEY)))
                .containsExactly(CORE_RULES_ID, SOURCEBOOK_ID, ADVENTURE_ID);
    }

    @Test
    void keepsAnAlreadyKnownCustomerId() throws Exception {
        DrivethruToken token = service.getToken(APPLICATION_KEY);
        token.setCustomerId(PRESET_CUSTOMER);

        DriveThruLibrarySnapshot snapshot = service.streamOwnedProductBatches(token, batch -> { });

        assertThat(snapshot.customerId()).isEqualTo(PRESET_CUSTOMER);
        assertThat(token.getCustomerId()).isEqualTo(PRESET_CUSTOMER);
    }

    @Test
    void abortsStreamingWhenTheListenerSupersedesTheRun() throws Exception {
        DrivethruToken token = service.getToken(APPLICATION_KEY);

        assertThatThrownBy(() -> service.streamOwnedProductBatches(token, batch -> {
            throw new SupersededSyncException("newer login generation");
        })).isInstanceOf(SupersededSyncException.class).hasMessage("newer login generation");

        verify(1, getRequestedFor(urlPathEqualTo(LIBRARY_PATH)));
    }

    @Test
    void requiresTokenAndListener() {
        DrivethruToken token = new DrivethruToken();

        assertThatThrownBy(() -> service.streamOwnedProductBatches(null, batch -> { }))
                .isInstanceOf(NullPointerException.class).hasMessage("token");
        assertThatThrownBy(() -> service.streamOwnedProductBatches(token, null))
                .isInstanceOf(NullPointerException.class).hasMessage("batchListener");
    }

    @Test
    void skipsBatchesWithoutPositiveIdsAndStopsWhenTheServerPageSizeIsNotReached() throws Exception {
        stubLibrary(STALE_TOKEN, library("{\"meta\":{\"currentPage\":1},\"data\":["
                + "{\"attributes\":{\"name\":\"no id\"}},{\"attributes\":{\"productId\":0}}]}"));
        List<DriveThruLibraryBatch> batches = new ArrayList<>();
        DrivethruToken token = token(STALE_TOKEN, null, null, null);

        DriveThruLibrarySnapshot snapshot = service.streamOwnedProductBatches(token, batches::add);

        assertThat(batches).isEmpty();
        assertThat(snapshot.productIds()).isEmpty();
        assertThat(snapshot.customerId()).isNull();
        assertThat(token.getCustomerId()).isNull();
        verify(1, getRequestedFor(urlPathEqualTo(LIBRARY_PATH)));
    }

    @Test
    void ignoresNonPositiveServerPageSizes() throws Exception {
        stubLibrary(STALE_TOKEN, library("{\"meta\":{\"itemsPerPage\":0},\"data\":[{\"attributes\":{\"productId\":" + CORE_RULES_ID + "}}]}"));

        DriveThruLibrarySnapshot snapshot = service.streamOwnedProductBatches(token(STALE_TOKEN, null, null, null), batch -> { });

        assertThat(snapshot.productIds()).containsExactly(CORE_RULES_ID);
        verify(1, getRequestedFor(urlPathEqualTo(LIBRARY_PATH)));
    }

    @Test
    void continuesWithoutLinksWhileFullPagesArriveAndStopsAtAnEmptyPage() throws Exception {
        String fullPage = IntStream.rangeClosed(FIRST_GENERATED_ID, DEFAULT_PAGE_SIZE)
                .mapToObj(id -> "{\"attributes\":{\"productId\":" + id + "}}")
                .collect(Collectors.joining(",", "{\"data\":[", "]}"));
        stubFor(get(urlPathEqualTo(LIBRARY_PATH)).atPriority(1)
                .withHeader(AUTHORIZATION, equalTo(STALE_TOKEN))
                .withQueryParam("page", equalTo("1"))
                .willReturn(library(fullPage)));
        stubFor(get(urlPathEqualTo(LIBRARY_PATH)).atPriority(1)
                .withHeader(AUTHORIZATION, equalTo(STALE_TOKEN))
                .withQueryParam("page", equalTo("2"))
                .willReturn(library("{\"links\":{\"next\":\"/ignored\"},\"data\":[]}")));

        DriveThruLibrarySnapshot snapshot = service.streamOwnedProductBatches(token(STALE_TOKEN, null, null, null), batch -> { });

        assertThat(snapshot.productIds()).hasSize(DEFAULT_PAGE_SIZE).startsWith(FIRST_GENERATED_ID);
        verify(getRequestedFor(urlPathEqualTo(LIBRARY_PATH))
                .withQueryParam("page", equalTo("2"))
                .withQueryParam("pageSize", equalTo("200")));
        verify(0, getRequestedFor(urlPathEqualTo(LIBRARY_PATH)).withQueryParam("page", equalTo(String.valueOf(THIRD_PAGE))));
    }

    @Test
    void renewsOnceDuringStreamingAndContinues() throws Exception {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(UNAUTHORIZED));
        DrivethruToken token = token(STALE_TOKEN, REFRESH_TOKEN, REFRESH_TOKEN_TTL, null);

        DriveThruLibrarySnapshot snapshot = service.streamOwnedProductBatches(token, batch -> { });

        assertThat(snapshot.productIds()).containsExactly(CORE_RULES_ID, SOURCEBOOK_ID, ADVENTURE_ID);
        assertThat(token.getAccessToken()).isEqualTo(ACCESS_TOKEN);
        verify(1, postRequestedFor(urlPathEqualTo(REFRESH_PATH)));
    }

    @Test
    void failsStreamingWhenTheRenewedSessionIsStillUnauthorized() {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(UNAUTHORIZED));
        stubLibrary("app-wiremock-still-stale", aResponseWithStatus(UNAUTHORIZED));
        stubAuthKey(OTHER_KEY, aResponse().withStatus(OK).withHeader(CONTENT_TYPE, JSON)
                .withBody("{\"token\":\"app-wiremock-still-stale\"}"));
        DrivethruToken token = token(STALE_TOKEN, null, null, OTHER_KEY);

        assertThatThrownBy(() -> service.streamOwnedProductBatches(token, batch -> { }))
                .isInstanceOf(NoValidTokenException.class);
        assertThat(reasons()).contains("renewal-exhausted");
        verify(2, getRequestedFor(urlPathEqualTo(LIBRARY_PATH)));
    }

    @Test
    void failsStreamingWhenTheSessionCannotBeRenewed() {
        stubLibrary(STALE_TOKEN, aResponseWithStatus(UNAUTHORIZED));

        assertThatThrownBy(() -> service.streamOwnedProductBatches(token(STALE_TOKEN, null, null, null), batch -> { }))
                .isInstanceOf(NoValidTokenException.class);
        verify(1, getRequestedFor(urlPathEqualTo(LIBRARY_PATH)));
    }

    // ---------------------------------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------------------------------

    private static DrivethruToken token(
            final String accessToken, final String refreshToken, final Long refreshTtl, final String applicationKey) {
        DrivethruToken token = new DrivethruToken();
        token.setAccessToken(accessToken);
        token.setRefreshToken(refreshToken);
        token.setRefreshTokenTTL(refreshTtl);
        token.setApplicationKey(applicationKey);
        return token;
    }

    private static ResponseDefinitionBuilder aResponseWithStatus(final int status) {
        return aResponse().withStatus(status).withHeader(CONTENT_TYPE, JSON);
    }

    private static ResponseDefinitionBuilder library(final String body) {
        return aResponse().withStatus(OK).withHeader(CONTENT_TYPE, JSON_API).withBody(body);
    }

    private static void stubAuthKey(
            final String applicationKey, final ResponseDefinitionBuilder response) {
        stubFor(post(urlPathEqualTo(AUTH_KEY_PATH)).atPriority(1)
                .withQueryParam("applicationKey", equalTo(applicationKey))
                .willReturn(response));
    }

    private static void stubLibrary(
            final String accessToken, final ResponseDefinitionBuilder response) {
        stubFor(get(urlPathEqualTo(LIBRARY_PATH)).atPriority(1)
                .withHeader(AUTHORIZATION, equalTo(accessToken))
                .willReturn(response));
    }

    private ILoggingEvent singleWarning() {
        List<ILoggingEvent> warnings = appender.list.stream()
                .filter(event -> event.getLevel() == Level.WARN)
                .toList();
        assertThat(warnings).hasSize(1);
        return warnings.get(0);
    }

    private Map<String, Object> upstreamFailure() {
        return appender.list.stream()
                .filter(event -> "DriveThruRPG HTTP request failed.".equals(event.getMessage()))
                .map(DriveThruRPGServiceTest::keyValues)
                .findFirst()
                .orElseThrow();
    }

    private List<Object> reasons() {
        return appender.list.stream()
                .map(DriveThruRPGServiceTest::keyValues)
                .filter(values -> values.containsKey("reason"))
                .map(values -> values.get("reason"))
                .toList();
    }

    private static Map<String, Object> keyValues(final ILoggingEvent event) {
        Map<String, Object> values = new HashMap<>();
        List<KeyValuePair> pairs = event.getKeyValuePairs();
        if (pairs != null) {
            pairs.forEach(pair -> values.put(pair.key, pair.value));
        }
        return values;
    }
}
