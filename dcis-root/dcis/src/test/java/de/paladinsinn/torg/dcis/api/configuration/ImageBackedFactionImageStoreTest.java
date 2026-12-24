/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.content.image.TorgImagesProperties;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import de.paladinsinn.torg.dcis.api.remote.PublicAddressPolicy;
import de.paladinsinn.torg.dcis.api.remote.RemoteImageProperties;
import de.paladinsinn.torg.dcis.application.port.out.FactionImageStorePort.StoredImage;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.service.HistoryService;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The faction images in the shared image function (ADR-042) and their wiring: stored and deleted as a privileged
 * user, read with their owner. All ids are synthetic.
 */
class ImageBackedFactionImageStoreTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-00000000d001");

    private final ImageCommand images = mock(ImageCommand.class);
    private final ImageQuery query = mock(ImageQuery.class);
    private final ImageBackedFactionImageStore store = new ImageBackedFactionImageStore(images, query);

    @Test
    void storesAndDeletesAsPrivilegedUser() {
        when(images.upload(any(), any())).thenReturn(Image.builder().id(ID).build());

        assertThat(store.store(new byte[]{1}, "test-orga")).isEqualTo(ID);
        store.delete(ID, "test-admin");

        verify(images).upload(new byte[]{1}, new ImageCaller("test-orga", true));
        verify(images).delete(ID, new ImageCaller("test-admin", true));
    }

    @Test
    void readsAnImageWithItsOwner() {
        when(query.findById(ID)).thenReturn(Optional.of(Image.builder().id(ID).owner("test-orga")
                .data(new byte[]{2}).build()));
        when(query.findById(UUID.fromString("00000000-0000-4000-8000-00000000d002"))).thenReturn(Optional.empty());

        assertThat(store.find(ID)).contains(new StoredImage("test-orga", new byte[]{2}));
        assertThat(store.find(UUID.fromString("00000000-0000-4000-8000-00000000d002"))).isEmpty();
    }

    @Test
    void needsBothUseCasesOfTheImageFunction() {
        assertThatNullPointerException().isThrownBy(() -> new ImageBackedFactionImageStore(null, query));
        assertThatNullPointerException().isThrownBy(() -> new ImageBackedFactionImageStore(images, null));
    }

    @Test
    void theConfigurationWiresTheImportWithTheSizeLimitAndTheClusterNetworks() throws Exception {
        FactionImageConfiguration configuration = new FactionImageConfiguration();
        RemoteImageProperties properties = new RemoteImageProperties();
        properties.setBlockedNetworks(List.of("11.96.0.0/12"));

        PublicAddressPolicy policy = configuration.publicAddressPolicy(properties);
        assertThat(policy.isPublic(InetAddress.getByName("11.96.0.1"))).isFalse();
        try (var fetcher = configuration.remoteImagePort(properties, new TorgImagesProperties(), policy)) {
            assertThat(fetcher).isNotNull();
        }
        assertThat(configuration.factionImageStorePort(images, query)).isInstanceOf(ImageBackedFactionImageStore.class);
        assertThat(configuration.factionImageService(mock(FactionPersistencePort.class),
                configuration.factionImageStorePort(images, query), url -> new byte[0],
                mock(ImageReferencePort.class), new ImagePolicy(),
                new HistoryService(mock(HistoryPersistencePort.class), (key, args) -> key, Clock.systemUTC()),
                Clock.systemUTC())).isNotNull();
    }
}
