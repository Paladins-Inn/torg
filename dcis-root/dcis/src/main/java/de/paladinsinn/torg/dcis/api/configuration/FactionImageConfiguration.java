/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.content.image.TorgImagesProperties;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import de.paladinsinn.torg.dcis.api.remote.HostResolver;
import de.paladinsinn.torg.dcis.api.remote.PublicAddressPolicy;
import de.paladinsinn.torg.dcis.api.remote.RemoteImageProperties;
import de.paladinsinn.torg.dcis.api.remote.SafeRemoteImageFetcher;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FactionImageStorePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.RemoteImagePort;
import de.paladinsinn.torg.dcis.application.service.FactionImageService;
import de.paladinsinn.torg.dcis.domain.model.FactionImagePolicy;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wiring of the faction images (ADR-042, ADR-043): the use case, the store in the shared image function, and the
 * image import that is guarded against server-side request forgery ({@code dcis.factions.images.import}).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(RemoteImageProperties.class)
public class FactionImageConfiguration {
    /**
     * @param properties the limits of the import.
     * @return the decision about public servers, with the configured networks of the cluster.
     */
    @Bean
    public PublicAddressPolicy publicAddressPolicy(final RemoteImageProperties properties) {
        return new PublicAddressPolicy(properties.getBlockedNetworks());
    }

    /**
     * @param properties the limits of the import.
     * @param images     the settings of the shared image function, the source of the size limit.
     * @param policy     the decision about public servers.
     * @return the adapter that downloads an image once.
     */
    @Bean(destroyMethod = "close")
    public SafeRemoteImageFetcher remoteImagePort(final RemoteImageProperties properties,
                                                  final TorgImagesProperties images,
                                                  final PublicAddressPolicy policy) {
        return new SafeRemoteImageFetcher(properties, images.getMaxSize().toBytes(), policy, HostResolver.SYSTEM,
                null);
    }

    /**
     * @param images the write use cases of the shared image function.
     * @param query  the read use case of the shared image function.
     * @return the store of the faction images.
     */
    @Bean
    public FactionImageStorePort factionImageStorePort(final ImageCommand images, final ImageQuery query) {
        return new ImageBackedFactionImageStore(images, query);
    }

    /**
     * @param persistence the persistence of the factions.
     * @param store       the store of the faction images.
     * @param remote      the image import.
     * @param references  the data objects that use an image.
     * @param imagePolicy the rules of the shared image function.
     * @param events     the publisher of the domain events; its listeners write the history.
     * @param dcisClock   the clock.
     * @return the use cases of the faction images ({@code FactionImageCommand}).
     */
    @Bean
    public FactionImageService factionImageService(
            final FactionPersistencePort persistence, final FactionImageStorePort store, final RemoteImagePort remote,
            final ImageReferencePort references, final ImagePolicy imagePolicy, final DcisEventPort events,
            final Clock dcisClock) {
        return new FactionImageService(persistence, store, remote, references, imagePolicy, new FactionImagePolicy(),
                events, dcisClock);
    }
}
