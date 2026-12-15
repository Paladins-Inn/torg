/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.client;

import de.paladinsinn.drivethru.products.OwnedProduct;
import de.paladinsinn.drivethru.products.Product;
import de.paladinsinn.drivethru.publishers.Publisher;
import de.paladinsinn.drivethru.resource.JsonApiCollectionDocument;
import de.paladinsinn.drivethru.resource.JsonApiDocument;
import de.paladinsinn.drivethru.token.DrivethruToken;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Spring configuration that wires up a {@link RestClient}-backed
 * {@link DriveThruRPGClient} proxy for the DriveThruRPG REST API.
 *
 * <p>Configuration is read from {@link DriveThruProperties}
 * ({@code drivethru.*} in {@code application.yaml}).</p>
 */
@Configuration
@EnableConfigurationProperties(DriveThruProperties.class)
@EnableResilientMethods
@Slf4j
public class DriveThruRPGClientConfig {

    public static final String REQUEST_DURATION = "drivethru.http.client.duration";
    public static final String REQUEST_COUNT = "drivethru.http.client.requests";

    private record CachedDelegate(String baseUrl, DriveThruRPGClient delegate) {
    }

    /**
     * Compatibility factory for clients constructed outside Spring.
     *
     * @param properties        DriveThruRPG connection properties
     * @param restClientBuilder builder of the underlying {@link RestClient}
     * @return client recording metrics in Micrometer's global registry
     */
    public DriveThruRPGClient driveThruRPGClient(final DriveThruProperties properties,
                                                 final RestClient.Builder restClientBuilder) {
        return driveThruRPGClient(properties, Metrics.globalRegistry, restClientBuilder);
    }

    /**
     * Creates the {@link DriveThruRPGClient} proxy backed by a {@link RestClient}.
     *
     * @param properties        DriveThruRPG connection properties
     * @param registry          registry for credential-free HTTP duration and count metrics
     * @param restClientBuilder builder provided by Spring Boot's RestClient auto-configuration; it is cloned for
     *                          every client so the shared builder is never changed
     * @return the proxy instance
     */
    @Bean
    public DriveThruRPGClient driveThruRPGClient(
            final DriveThruProperties properties, final MeterRegistry registry,
            final RestClient.Builder restClientBuilder) {
        log.info("Configuring DriveThruRPG REST client. baseUrl={}, connectTimeout={}, readTimeout={}",
                properties.getBaseUrl(), properties.getConnectTimeout(), properties.getReadTimeout());

        final AtomicReference<CachedDelegate> cached = new AtomicReference<>(
                new CachedDelegate(properties.getBaseUrl(), buildDelegate(properties, restClientBuilder)));

        return new DriveThruRPGClient() {
            private DriveThruRPGClient current() {
                String activeUrl = properties.getBaseUrl();
                CachedDelegate existing = cached.get();
                if (Objects.equals(existing.baseUrl(), activeUrl)) {
                    return existing.delegate();
                }
                CachedDelegate updated = new CachedDelegate(activeUrl, buildDelegate(properties, restClientBuilder));
                cached.set(updated);
                return updated.delegate();
            }

            @Override
            public DrivethruToken authenticate(
                    final String applicationKey,
                    final Map<String, Object> body) {
                return measure(registry, "token-exchange", () -> current().authenticate(applicationKey, body));
            }

            @Override
            public DrivethruToken refreshSession(
                    final String refreshCookie,
                    final Map<String, Object> body) {
                return measure(registry, "token-refresh", () -> current().refreshSession(refreshCookie, body));
            }

            @Override
            public JsonApiCollectionDocument<OwnedProduct> getOrderProducts(
                    final String authorization,
                    final int page,
                    final int pageSize,
                    final int archived,
                    final int getChecksum,
                    final int getFilters) {
                return measure(registry, "library-page", () -> current().getOrderProducts(
                        authorization, page, pageSize, archived, getChecksum, getFilters));
            }

            @Override
            public JsonApiDocument<OwnedProduct> getOrderProduct(
                    final String authorization,
                    final long orderProductId) {
                return measure(registry, "order-product", () -> current().getOrderProduct(authorization, orderProductId));
            }

            @Override
            public JsonApiDocument<Publisher> getPublisherDocument(final String publisherId) {
                return measure(registry, "publisher", () -> current().getPublisherDocument(publisherId));
            }

            @Override
            public JsonApiDocument<Product> getProductDocument(final String productId) {
                return measure(registry, "product", () -> current().getProductDocument(productId));
            }
        };
    }

    private <T> T measure(final MeterRegistry registry, final String operation, final Supplier<T> request) {
        Timer.Sample sample = Timer.start(registry);
        String outcome = "error";
        try {
            T response = request.get();
            outcome = "success";
            return response;
        } finally {
            String[] tags = {"operation", operation, "outcome", outcome};
            sample.stop(registry.timer(REQUEST_DURATION, tags));
            registry.counter(REQUEST_COUNT, tags).increment();
        }
    }

    private DriveThruRPGClient buildDelegate(final DriveThruProperties properties,
                                             final RestClient.Builder restClientBuilder) {
        final SimpleClientHttpRequestFactory requestFactory = createRequestFactory(
                properties.getConnectTimeout(), properties.getReadTimeout());

        final RestClient restClient = restClientBuilder.clone()
                .baseUrl(properties.getBaseUrl())
                .requestFactory(requestFactory)
                .build();

        final HttpServiceProxyFactory factory = HttpServiceProxyFactory
                .builderFor(RestClientAdapter.create(restClient))
                .build();

        return factory.createClient(DriveThruRPGClient.class);
    }

    private SimpleClientHttpRequestFactory createRequestFactory(
            final Duration connectTimeout, final Duration readTimeout) {
        final SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        return factory;
    }
}
