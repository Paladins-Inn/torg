/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.remote;

import de.paladinsinn.torg.core.application.image.RemoteImageImport;
import de.paladinsinn.torg.core.content.image.TorgImagesProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the image import from other websites (ADR-042), opt-in with {@code torg.images.remote-import.enabled=true}. The
 * adapter needs Apache HttpClient 5, an optional dependency of {@code torg-content}: an application that enables the
 * import declares {@code org.apache.httpcomponents.client5:httpclient5} itself. If the property is set and the library
 * is missing, the application refuses to start with a clear message.
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "torg.images.remote-import", name = "enabled", havingValue = "true")
@EnableConfigurationProperties({RemoteImageImportProperties.class, TorgImagesProperties.class})
public class TorgRemoteImageImportAutoConfiguration {
    /** A class of Apache HttpClient 5 that the adapter needs. */
    static final String HTTP_CLIENT = "org.apache.hc.client5.http.impl.classic.HttpClients";

    /**
     * @param properties the limits of the import.
     * @return the decision about public servers, with the configured networks of the cluster.
     */
    @Bean
    @ConditionalOnMissingBean
    public PublicAddressPolicy torgPublicAddressPolicy(final RemoteImageImportProperties properties) {
        return new PublicAddressPolicy(properties.getBlockedNetworks());
    }

    /** The adapter, only with Apache HttpClient 5 on the class path. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = HTTP_CLIENT)
    static class HttpClientImport {
        /**
         * @param properties the limits of the import.
         * @param images     the settings of the shared image function, the source of the size limit.
         * @param policy     the decision about public servers.
         * @return the adapter that downloads an image once.
         */
        @Bean(destroyMethod = "close")
        @ConditionalOnMissingBean(RemoteImageImport.class)
        SafeRemoteImageFetcher torgRemoteImageImport(final RemoteImageImportProperties properties,
                                                     final TorgImagesProperties images,
                                                     final PublicAddressPolicy policy) {
            return new SafeRemoteImageFetcher(properties, images.getMaxSize().toBytes(), policy, HostResolver.SYSTEM,
                    null);
        }
    }

    /** Fails fast if the import is enabled without Apache HttpClient 5. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnMissingClass(HTTP_CLIENT)
    static class MissingHttpClient {
        /**
         * @return never.
         * @throws IllegalStateException always: the library is missing.
         */
        @Bean
        RemoteImageImport torgRemoteImageImport() {
            throw new IllegalStateException("torg.images.remote-import.enabled is true, but Apache HttpClient 5 is not"
                    + " on the class path. Add org.apache.httpcomponents.client5:httpclient5 to the application or"
                    + " disable the image import.");
        }
    }
}
