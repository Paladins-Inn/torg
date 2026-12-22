/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import de.paladinsinn.drivethru.client.DriveThruRPGClient;
import de.paladinsinn.drivethru.products.OwnedProduct;
import de.paladinsinn.drivethru.products.Product;
import de.paladinsinn.drivethru.publishers.Publisher;
import de.paladinsinn.drivethru.resource.JsonApiCollectionDocument;
import de.paladinsinn.drivethru.resource.JsonApiDocument;
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

/**
 * Service layer for the DriveThruRPG vBeta REST and JSON:API endpoints.
 *
 * <p>Wraps the low-level {@link DriveThruRPGClient} and adds caching,
 * session refresh / re-authentication, and JSON:API pagination. Library pages after the first one
 * are fetched in a bounded sliding window and consumed in page order (ADR-023).</p>
 */
@Service
@Slf4j
public class DriveThruRPGService {

    /** DriveThruRPG returns at most 50 library items per page, whatever {@code pageSize} requests. */
    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int EXCLUDE_ARCHIVED = 0;
    private static final int NO_CHECKSUMS = 0;
    private static final int NO_FILTERS = 0;
    private static final int SEQUENTIAL = 1;
    private static final Duration TOKEN_REFRESH_MARGIN = Duration.ofMinutes(10);
    /**
     * Unavailable library pages in a row that end the run: DriveThruRPG is down rather than slow for one page.
     */
    private static final int UNAVAILABLE_PAGES_ABORTING_THE_RUN = 3;

    private record OrderProductPage(List<OwnedProduct> products, boolean hasNext, int pageSize) {
    }

    /**
     * Result of one library page request; exactly one of the three outcomes is set.
     *
     * @param page         successfully fetched page, or {@code null}
     * @param unauthorized {@code true} when DriveThruRPG answered {@code 401}
     * @param failure      any other failure, or {@code null}
     * @param unavailable  {@code true} when the failure is DriveThruRPG not delivering the page (after the client's
     *                     retries), which the run survives by skipping the page
     */
    private record PageOutcome(
            OrderProductPage page,
            boolean unauthorized,
            RuntimeException failure,
            boolean unavailable) {
    }

    /**
     * DriveThruRPG did not deliver a library page: transport failure, timeout, or an error status other than
     * {@code 401} and {@code 403}, after the client's retries.
     */
    private static final class LibraryPageUnavailableException extends AuthenticationServiceException {

        private static final long serialVersionUID = 1L;

        // Explicit constructor: it only passes a fixed message to super(...); Lombok has no feature for that.
        LibraryPageUnavailableException() {
            super("DriveThruRPG library service unavailable.");
        }
    }

    private final DriveThruRPGClient client;
    private final int parallelRequests;
    private final Set<Integer> publisherIds;
    private final Executor pageExecutor;

    /**
     * Creates a service that loads library pages sequentially without a publisher filter.
     *
     * <p>Explicit constructor: it supplies sequential loading defaults, which Lombok cannot express.
     *
     * @param client DriveThruRPG REST client
     */
    public DriveThruRPGService(final DriveThruRPGClient client) {
        this(client, SEQUENTIAL, List.of(), Runnable::run);
    }

    /**
     * Creates the application service with the configured parallel page loading and publisher filter.
     *
     * <p>Explicit constructor: Spring injects it with a {@code @Qualifier} parameter and reads the load properties.
     *
     * @param client       DriveThruRPG REST client
     * @param properties   library loading properties ({@code drivethru.library.load})
     * @param pageExecutor shared executor performing the page requests
     */
    @Autowired
    public DriveThruRPGService(
            final DriveThruRPGClient client,
            final DriveThruLibraryLoadConfig.DriveThruLibraryLoadProperties properties,
            @Qualifier(DriveThruLibraryLoadConfig.PAGE_EXECUTOR) final Executor pageExecutor) {
        this(client, properties.getParallelRequests(), properties.getPublisherIds(), pageExecutor);
    }

    // Explicit constructor: it bounds the parallel requests and copies the publisher IDs, which Lombok cannot express.
    DriveThruRPGService(
            final DriveThruRPGClient client,
            final int parallelRequests,
            final Collection<Integer> publisherIds,
            final Executor pageExecutor) {
        this.client = Objects.requireNonNull(client, "client");
        this.parallelRequests = Math.max(SEQUENTIAL, parallelRequests);
        this.publisherIds = publisherIds == null ? Set.of() : publisherIds.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
        this.pageExecutor = Objects.requireNonNull(pageExecutor, "pageExecutor");
    }

    // -------------------------------------------------------------------------
    // Token
    // -------------------------------------------------------------------------

    /**
     * Retrieves a token for the given API key without an application-wide credential cache.
     *
     * @param apiKey DriveThruRPG Application Key
     * @return a valid {@link DrivethruToken}
     * @throws NoValidTokenException if the token cannot be obtained
     */
    public DrivethruToken getToken(final String apiKey) throws NoValidTokenException {
        return requestToken(apiKey, "token-exchange");
    }

    private DrivethruToken requestToken(final String apiKey, final String operation) throws NoValidTokenException {
        log.atDebug()
                .addKeyValue("operation", operation)
                .addKeyValue("endpoint", "/auth_key")
                .addKeyValue("httpMethod", "POST")
                .log("DriveThruRPG token request started.");
        if (apiKey == null || apiKey.isBlank()) {
            log.atDebug()
                    .addKeyValue("operation", operation)
                    .addKeyValue("reason", "missing-api-key")
                    .log("DriveThruRPG token request skipped: API key is missing or blank.");
            throw new NoValidTokenException();
        }
        final DrivethruToken token;
        try {
            token = client.authenticate(apiKey);
        } catch (final HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden e) {
            logUpstreamFailure(operation, "/auth_key", null, e);
            throw new NoValidTokenException();
        } catch (final RestClientException e) {
            logUpstreamFailure(operation, "/auth_key", null, e);
            logServiceWarning("DriveThruRPG token request failed.", e);
            throw new AuthenticationServiceException("DriveThruRPG token service unavailable.");
        }
        validateAccessToken(token, operation, "/auth_key");
        token.setApplicationKey(apiKey);
        log.debug("Obtained DriveThruRPG access token.");
        return token;
    }

    private Optional<DrivethruToken> tryRefreshToken(final DrivethruToken currentToken) {
        String refreshToken = currentToken.getRefreshToken();
        if (refreshToken == null || refreshToken.isBlank()) {
            return Optional.empty();
        }
        if (currentToken.isRefreshTokenExpiredAt(Instant.now())) {
            log.atDebug()
                    .addKeyValue("operation", "token-refresh")
                    .addKeyValue("reason", "refresh-token-expired")
                    .log("DriveThruRPG refresh token expired; skipping cookie refresh.");
            return Optional.empty();
        }
        log.atDebug()
                .addKeyValue("operation", "token-refresh")
                .addKeyValue("endpoint", "/auth/refresh")
                .addKeyValue("httpMethod", "POST")
                .log("DriveThruRPG token refresh started.");
        final DrivethruToken refreshed;
        try {
            refreshed = client.refreshToken(refreshToken);
        } catch (final HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden e) {
            logUpstreamFailure("token-refresh", "/auth/refresh", null, e);
            log.atDebug()
                    .addKeyValue("operation", "token-refresh")
                    .addKeyValue("reason", "refresh-rejected")
                    .log("DriveThruRPG refresh token rejected; falling back to application key exchange.");
            return Optional.empty();
        } catch (final RestClientException e) {
            logUpstreamFailure("token-refresh", "/auth/refresh", null, e);
            logServiceWarning("DriveThruRPG token refresh request failed.", e);
            throw new AuthenticationServiceException("DriveThruRPG token service unavailable.");
        }
        validateAccessToken(refreshed, "token-refresh", "/auth/refresh");
        return Optional.of(refreshed);
    }

    private void validateAccessToken(
            final DrivethruToken token,
            final String operation,
            final String endpoint) {
        boolean accessTokenPresent = token != null && token.getAccessToken() != null
                && !token.getAccessToken().isBlank();
        log.atDebug()
                .addKeyValue("operation", operation)
                .addKeyValue("endpoint", endpoint)
                .addKeyValue("responsePresent", token != null)
                .addKeyValue("accessTokenPresent", accessTokenPresent)
                .addKeyValue("refreshTokenPresent", token != null && token.getRefreshToken() != null
                        && !token.getRefreshToken().isBlank())
                .log("DriveThruRPG token response received.");
        if (!accessTokenPresent) {
            log.warn("DriveThruRPG token response did not contain an access token.");
            throw new AuthenticationServiceException("Invalid DriveThruRPG token response.");
        }
    }

    // -------------------------------------------------------------------------
    // Products
    // -------------------------------------------------------------------------

    /**
     * Retrieves (and caches) data for a single catalog product.
     *
     * @param productId DriveThruRPG product id
     * @return the product, or empty if not found
     */
    @Cacheable("drivethru.product")
    public Optional<Product> getProduct(final String productId) {
        log.trace("Retrieving product. productId={}", productId);
        try {
            final Optional<Product> result = Product.fromDocument(client.getProductDocument(productId));
            log.debug("Retrieved product. productId={}, present={}", productId, result.isPresent());
            return result;
        } catch (final HttpClientErrorException.NotFound e) {
            log.debug("DriveThruRPG product not found. productId={}", productId);
            return Optional.empty();
        }
    }

    // -------------------------------------------------------------------------
    // Publishers
    // -------------------------------------------------------------------------

    /**
     * Retrieves (and caches) data for a single publisher.
     *
     * @param publisherId DriveThruRPG publisher id
     * @return the publisher, or empty if not found
     */
    @SuppressWarnings("unused")
    @Cacheable("drivethru.publisher")
    public Optional<Publisher> getPublisher(final String publisherId) {
        log.trace("Retrieving publisher. publisherId={}", publisherId);
        try {
            final JsonApiDocument<Publisher> document = client.getPublisherDocument(publisherId);
            final Optional<Publisher> result = document != null ? document.getAttributes() : Optional.empty();
            log.debug("Retrieved publisher. publisherId={}, present={}", publisherId, result.isPresent());
            return result;
        } catch (final HttpClientErrorException.NotFound e) {
            log.debug("DriveThruRPG publisher not found. publisherId={}", publisherId);
            return Optional.empty();
        }
    }

    // -------------------------------------------------------------------------
    // Owned products
    // -------------------------------------------------------------------------

    /**
     * Retrieves a single page of owned products for the given API key.
     *
     * @param apiKey    DriveThruRPG API key
     * @param page      1-based page number
     * @param pageSize  items per page
     * @param archived  {@code 0} = exclude archived, {@code 1} = include archived
     * @return list of owned products on the requested page
     * @throws NoValidTokenException if the session token cannot be obtained
     */
    @SuppressWarnings("unused")
    public List<OwnedProduct> getOwnedProducts(
            final String apiKey, final int page, final int pageSize, final int archived)
            throws NoValidTokenException {
        log.trace("Retrieving owned products. page={}, pageSize={}, archived={}",
                page, pageSize, archived);
        final DrivethruToken token = getToken(apiKey);
        return getOwnedProducts(token, page, pageSize, archived);
    }

    /**
     * Retrieves a single page of owned products using a pre-obtained token.
     *
     * @param token     valid DriveThruRPG session token
     * @param page      1-based page number
     * @param pageSize  items per page
     * @param archived  {@code 0} = exclude archived, {@code 1} = include archived
     * @return list of owned products on the requested page
     */
    public List<OwnedProduct> getOwnedProducts(
            final DrivethruToken token, final int page, final int pageSize, final int archived) {
        try {
            return fetchOrderProductPage(token, page, pageSize, archived).products();
        } catch (final HttpClientErrorException.Unauthorized e) {
            try {
                renewToken(token);
                return fetchOrderProductPage(token, page, pageSize, archived).products();
            } catch (final NoValidTokenException | HttpClientErrorException.Unauthorized rejected) {
                if (rejected instanceof NoValidTokenException) {
                    log.atDebug()
                            .addKeyValue("operation", "token-renewal")
                            .addKeyValue("reason", "renewal-rejected")
                            .log("DriveThruRPG token renewal was rejected.");
                } else {
                    logRenewalExhausted(page);
                }
                throw new BadCredentialsException("DriveThruRPG session is no longer valid.");
            }
        }
    }

    /**
     * Retrieves the complete list of owned product ids, iterating
     * through all JSON:API pages automatically.
     *
     * @param token valid DriveThruRPG session token
     * @return ids of all products owned by the token holder
     * @throws NoValidTokenException if no valid token is available
     */
    public List<Integer> getIdsOfOwnedProducts(final DrivethruToken token)
            throws NoValidTokenException {
        return streamOwnedProductBatches(token, batch -> { }).productIds();
    }

    /**
     * Streams the JSON:API library pages, invoking {@code batchListener} for each non-empty page in
     * ascending page order and returning an immutable, deduplicated snapshot on completion.
     *
     * <p>Page 1 is fetched alone; further pages are requested speculatively in a sliding window of at
     * most {@code parallelRequests} concurrent requests. Only the calling thread consumes results,
     * invokes the listener and renews the token, so batch order and snapshot equal sequential loading.
     * The first page that is empty or has no {@code next} link ends the run; outcomes of pages behind
     * it are discarded (ADR-023).</p>
     *
     * <p>A page DriveThruRPG does not deliver even after the client's retries counts as empty: the run
     * continues and returns an incomplete snapshot. Three such pages in a row end the run with an
     * {@link AuthenticationServiceException} (ADR-023).</p>
     *
     * @param token         valid DriveThruRPG session token (may be a key-free session copy)
     * @param batchListener callback receiving each page batch in ascending page order
     * @return deduplicated library snapshot, incomplete when pages were skipped
     * @throws NoValidTokenException if the token expires and cannot be renewed
     */
    public DriveThruLibrarySnapshot streamOwnedProductBatches(
            final DrivethruToken token,
            final LibraryBatchListener batchListener)
            throws NoValidTokenException {
        Objects.requireNonNull(token, "token");
        Objects.requireNonNull(batchListener, "batchListener");
        refreshIfExpiringSoon(token);
        final LinkedHashSet<Integer> collectedIds = new LinkedHashSet<>(DEFAULT_PAGE_SIZE);
        String resolvedCustomerId = token.getCustomerId();

        final TreeMap<Integer, CompletableFuture<PageOutcome>> inFlight = new TreeMap<>();
        int nextToLaunch = 1;
        int nextToProcess = 1;
        int pageSize = DEFAULT_PAGE_SIZE;
        boolean renewed = false;
        final List<Integer> skippedPages = new ArrayList<>();
        int unavailableInARow = 0;
        while (true) {
            // Until page 1 told us the effective page size and whether more pages exist, nothing is speculative.
            int window = nextToProcess == 1 ? SEQUENTIAL : parallelRequests;
            while (inFlight.size() < window) {
                final int page = nextToLaunch++;
                final int size = pageSize;
                inFlight.put(page, CompletableFuture.supplyAsync(() -> fetchOutcome(token, page, size), pageExecutor));
            }
            PageOutcome outcome = inFlight.remove(nextToProcess).join();
            if (outcome.unauthorized()) {
                // Workers read the token; renew only after every in-flight request has finished.
                inFlight.values().forEach(CompletableFuture::join);
                inFlight.clear();
                if (renewed) {
                    logRenewalExhausted(nextToProcess);
                    throw new NoValidTokenException();
                }
                renewToken(token);
                renewed = true;
                nextToLaunch = nextToProcess;
                continue;
            }
            if (outcome.failure() != null) {
                if (!outcome.unavailable() || ++unavailableInARow >= UNAVAILABLE_PAGES_ABORTING_THE_RUN) {
                    throw outcome.failure();
                }
                // Skipped like an empty page that has a next one: whatever follows is still loaded.
                skippedPages.add(nextToProcess);
                nextToProcess++;
                continue;
            }
            unavailableInARow = 0;
            OrderProductPage currentPage = outcome.page();
            List<Integer> pageIds = currentPage.products().stream()
                    .filter(this::matchesPublisherFilter)
                    .map(OwnedProduct::getId)
                    .filter(id -> id > 0)
                    .distinct()
                    .toList();
            String pageCustomerId = currentPage.products().stream()
                    .map(OwnedProduct::getCustomerId)
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .findFirst()
                    .orElse(null);
            if (resolvedCustomerId == null && pageCustomerId != null) {
                resolvedCustomerId = pageCustomerId;
            }
            if (!pageIds.isEmpty()) {
                collectedIds.addAll(pageIds);
                batchListener.onBatch(new DriveThruLibraryBatch(nextToProcess, pageIds, pageCustomerId));
            }
            if (!currentPage.hasNext()) {
                break;
            }
            if (nextToProcess == 1) {
                pageSize = currentPage.pageSize();
            }
            nextToProcess++;
        }
        log.debug("Collected all owned product ids. total={}", collectedIds.size());
        if (!skippedPages.isEmpty()) {
            log.atWarn()
                    .addKeyValue("event.action", "drivethru-library-incomplete")
                    .addKeyValue("skippedPages", skippedPages.toString())
                    .addKeyValue("productCount", collectedIds.size())
                    .log("DriveThruRPG library loaded without the pages DriveThruRPG did not deliver.");
        }
        return DriveThruLibrarySnapshot.of(collectedIds, resolvedCustomerId, Instant.now(), skippedPages.isEmpty());
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private PageOutcome fetchOutcome(final DrivethruToken token, final int page, final int pageSize) {
        try {
            return new PageOutcome(fetchOrderProductPage(token, page, pageSize, EXCLUDE_ARCHIVED), false, null, false);
        } catch (final HttpClientErrorException.Unauthorized e) {
            return new PageOutcome(null, true, null, false);
        } catch (final LibraryPageUnavailableException e) {
            return new PageOutcome(null, false, e, true);
        } catch (final RuntimeException e) {
            return new PageOutcome(null, false, e, false);
        }
    }

    private boolean matchesPublisherFilter(final OwnedProduct product) {
        if (publisherIds.isEmpty()) {
            return true;
        }
        Integer publisherId = product.getRoyaltyPublisherId();
        return publisherId != null && publisherIds.contains(publisherId);
    }

    private void refreshIfExpiringSoon(final DrivethruToken token) {
        Optional<Instant> expiry = token.accessTokenExpiry();
        if (expiry.isEmpty() || expiry.get().isAfter(Instant.now().plus(TOKEN_REFRESH_MARGIN))) {
            return;
        }
        log.atDebug()
                .addKeyValue("operation", "token-renewal")
                .addKeyValue("reason", "access-token-expiring")
                .log("DriveThruRPG access token expires soon; renewing before the library load.");
        try {
            renewToken(token);
        } catch (final NoValidTokenException e) {
            log.atDebug()
                    .addKeyValue("operation", "token-renewal")
                    .addKeyValue("reason", "early-renewal-rejected")
                    .log("DriveThruRPG early token renewal failed; continuing with the current token.");
        }
    }

    private OrderProductPage fetchOrderProductPage(
            final DrivethruToken token, final int page, final int pageSize, final int archived) {
        log.atDebug()
                .addKeyValue("operation", "library-fetch")
                .addKeyValue("endpoint", "/order_products")
                .addKeyValue("httpMethod", "GET")
                .addKeyValue("page", page)
                .addKeyValue("pageSize", pageSize)
                .addKeyValue("archived", archived)
                .log("DriveThruRPG library request started.");
        final JsonApiCollectionDocument<OwnedProduct> document;
        try {
            document = client.getOrderProducts(
                    token.getBearerToken(), page, pageSize, archived, NO_CHECKSUMS, NO_FILTERS);
        } catch (final HttpClientErrorException.Unauthorized e) {
            logUpstreamFailure("library-fetch", "/order_products", page, e);
            throw e;
        } catch (final HttpClientErrorException.Forbidden e) {
            logUpstreamFailure("library-fetch", "/order_products", page, e);
            throw new BadCredentialsException("DriveThruRPG library access denied.");
        } catch (final RestClientException e) {
            logUpstreamFailure("library-fetch", "/order_products", page, e);
            logServiceWarning("DriveThruRPG library request failed.", e);
            throw new LibraryPageUnavailableException();
        }
        if (document == null || document.getData() == null) {
            log.atDebug()
                    .addKeyValue("operation", "library-fetch")
                    .addKeyValue("page", page)
                    .addKeyValue("reason", "missing-product-array")
                    .log("DriveThruRPG library response is missing.");
            log.warn("DriveThruRPG library response did not contain a JSON:API data array.");
            throw new AuthenticationServiceException("Invalid DriveThruRPG library response.");
        }
        List<OwnedProduct> products = document.getAttributesList();
        if (token.getCustomerId() == null) {
            products.stream()
                    .map(OwnedProduct::getCustomerId)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .ifPresent(id -> token.setCustomerId(String.valueOf(id)));
        }
        int effectivePageSize = document.getMeta() != null && document.getMeta().getItemsPerPage() != null
                && document.getMeta().getItemsPerPage() > 0 ? document.getMeta().getItemsPerPage() : pageSize;
        boolean hasNext = !products.isEmpty()
                && (document.getLinks() != null ? document.getLinks().hasNext() : products.size() >= effectivePageSize);
        log.atDebug()
                .addKeyValue("operation", "library-fetch")
                .addKeyValue("page", page)
                .addKeyValue("productCount", products.size())
                .addKeyValue("hasNext", hasNext)
                .log("DriveThruRPG library response received.");
        return new OrderProductPage(products, hasNext, effectivePageSize);
    }

    private void renewToken(final DrivethruToken token) throws NoValidTokenException {
        // Prefer the cookie-based /auth/refresh endpoint when an unexpired refresh token exists;
        // re-exchange the application key only when the request-local token carries one (D9).
        DrivethruToken replacement = tryRefreshToken(token).orElse(null);
        if (replacement == null) {
            String applicationKey = token.getApplicationKey();
            if (applicationKey == null || applicationKey.isBlank()) {
                log.atDebug()
                        .addKeyValue("operation", "token-renewal")
                        .addKeyValue("reason", "refresh-only-unrenewable")
                        .log("DriveThruRPG session token cannot be renewed without an application key.");
                throw new NoValidTokenException();
            }
            replacement = requestToken(applicationKey, "token-renewal");
        }
        token.setAccessToken(replacement.getAccessToken());
        if (replacement.getRefreshToken() != null && !replacement.getRefreshToken().isBlank()) {
            token.setRefreshToken(replacement.getRefreshToken());
        }
        if (replacement.getRefreshTokenTTL() != null) {
            token.setRefreshTokenTTL(replacement.getRefreshTokenTTL());
        }
    }

    private void logRenewalExhausted(final int page) {
        log.atDebug()
                .addKeyValue("operation", "library-fetch")
                .addKeyValue("page", page)
                .addKeyValue("reason", "renewal-exhausted")
                .log("DriveThruRPG library access still unauthorized after token renewal.");
    }

    private void logServiceWarning(final String message, final RestClientException failure) {
        // Upstream exceptions can contain credentials in their URL or response body; emit only class names and status.
        log.atWarn()
                .addKeyValue("upstream", "drivethrurpg")
                .addKeyValue("statusCode",
                        failure instanceof RestClientResponseException http ? http.getStatusCode().value() : null)
                .addKeyValue("exceptionClass", failure.getClass().getName())
                .addKeyValue("causeClass", failure.getMostSpecificCause().getClass().getName())
                .log(message);
    }

    private void logUpstreamFailure(
            final String operation, final String endpoint, final Integer page, final RestClientException failure) {
        LoggingEventBuilder event = log.atDebug()
                .addKeyValue("upstream", "drivethrurpg")
                .addKeyValue("operation", operation)
                .addKeyValue("endpoint", endpoint)
                .addKeyValue("exceptionClass", failure.getClass().getName())
                .addKeyValue("causeClass", failure.getMostSpecificCause().getClass().getName());
        if (page != null) {
            event = event.addKeyValue("page", page);
        }
        if (failure instanceof RestClientResponseException response) {
            event = event.addKeyValue("statusCode", response.getStatusCode().value())
                    .addKeyValue("responseBodyBytes", response.getResponseBodyAsByteArray().length);
        }
        // Exception messages, stack traces, headers and bodies can contain credentials.
        event.log("DriveThruRPG HTTP request failed.");
    }
}
