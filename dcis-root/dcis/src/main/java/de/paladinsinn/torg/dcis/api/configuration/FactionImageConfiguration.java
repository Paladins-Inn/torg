/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.RemoteImageImport;
import de.paladinsinn.torg.core.content.image.ImageCallerResolver;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import de.paladinsinn.torg.dcis.api.remote.SharedRemoteImagePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FactionImageStorePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.RemoteImagePort;
import de.paladinsinn.torg.dcis.application.service.FactionImageService;
import de.paladinsinn.torg.dcis.domain.model.FactionImagePolicy;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.ImageCallers;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.time.Clock;

/**
 * Wiring of the faction images (ADR-042, ADR-043): the use case, the store in the shared image function, and the
 * image import over the shared import of torg-content ({@code torg.images.remote-import}).
 */
@Configuration(proxyBeanMethods = false)
public class FactionImageConfiguration {
    /**
     * @param environment the settings.
     * @return the carry-over of the former settings {@code dcis.factions.images.import.*} to the shared import.
     */
    @Bean
    public static LegacyImageImportProperties legacyImageImportProperties(final Environment environment) {
        return new LegacyImageImportProperties(environment);
    }

    /**
     * @param remote the shared image import of torg-content; absent if {@code torg.images.remote-import.enabled} is
     *               false.
     * @return the image import of the faction images.
     */
    @Bean
    public SharedRemoteImagePort remoteImagePort(final ObjectProvider<RemoteImageImport> remote) {
        return new SharedRemoteImagePort(remote.getIfAvailable());
    }

    /**
     * @param callers translates the authentication into the caller.
     * @return the owner of an image uploaded through the REST API: the user profile of the caller (ADR-042).
     */
    @Bean
    public ImageCallerResolver imageCallerResolver(final OperativeCallerFactory callers) {
        return (authentication, privileged) -> ImageCallers.of(callers.from(authentication), privileged);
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
