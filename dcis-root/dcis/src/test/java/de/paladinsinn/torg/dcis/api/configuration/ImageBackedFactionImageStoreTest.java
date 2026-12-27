/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.RemoteImageImport;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FactionImageStorePort.StoredImage;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Clock;
import java.util.Optional;
import java.util.Set;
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

    private static final UUID ORGA_PROFILE = UUID.fromString("00000000-0000-4000-8000-00000000d003");
    private static final OperativeCaller ORGA = new OperativeCaller("test-orga", Set.of("ORGA"), ORGA_PROFILE);
    private static final OperativeCaller WITHOUT_PROFILE = new OperativeCaller("test-admin", Set.of("ADMIN"));

    private final ImageCommand images = mock(ImageCommand.class);
    private final ImageQuery query = mock(ImageQuery.class);
    private final ImageBackedFactionImageStore store = new ImageBackedFactionImageStore(images, query);

    @Test
    void storesAndDeletesAsPrivilegedUser() {
        when(images.upload(any(), any())).thenReturn(Image.builder().id(ID).build());

        assertThat(store.store(new byte[]{1}, ORGA)).isEqualTo(ID);
        store.delete(ID, WITHOUT_PROFILE);

        verify(images).upload(new byte[]{1}, new ImageCaller(ORGA_PROFILE.toString(), "test-orga", true));
        verify(images).delete(ID, new ImageCaller(null, "test-admin", true));
    }

    @Test
    void readsAnImageWithItsOwner() {
        when(query.findById(ID)).thenReturn(Optional.of(Image.builder().id(ID).owner(ORGA_PROFILE.toString())
                .data(new byte[]{2}).build()));
        when(query.findById(UUID.fromString("00000000-0000-4000-8000-00000000d002"))).thenReturn(Optional.empty());

        assertThat(store.find(ID, ORGA)).contains(new StoredImage(true, new byte[]{2}));
        assertThat(store.find(ID, WITHOUT_PROFILE)).contains(new StoredImage(false, new byte[]{2}));
        assertThat(store.find(UUID.fromString("00000000-0000-4000-8000-00000000d002"), ORGA)).isEmpty();
    }

    @Test
    void needsBothUseCasesOfTheImageFunction() {
        assertThatNullPointerException().isThrownBy(() -> new ImageBackedFactionImageStore(null, query));
        assertThatNullPointerException().isThrownBy(() -> new ImageBackedFactionImageStore(images, null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void theConfigurationWiresTheImportWithTheSizeLimitAndTheClusterNetworks() {
        // The size limit and the cluster networks of the import are wired and tested in torg-content
        // (TorgRemoteImageImportAutoConfigurationTest); the DCIS wires the shared import into its port.
        FactionImageConfiguration configuration = new FactionImageConfiguration();
        ObjectProvider<RemoteImageImport> remote = mock(ObjectProvider.class);
        when(remote.getIfAvailable()).thenReturn(url -> new byte[]{1}, (RemoteImageImport) null);

        assertThat(configuration.remoteImagePort(remote).enabled()).isTrue();
        assertThat(configuration.remoteImagePort(remote).enabled()).isFalse();
        assertThat(configuration.factionImageStorePort(images, query)).isInstanceOf(ImageBackedFactionImageStore.class);
        assertThat(configuration.factionImageService(mock(FactionPersistencePort.class),
                configuration.factionImageStorePort(images, query), url -> new byte[0],
                mock(ImageReferencePort.class), new ImagePolicy(),
                DcisEventPort.NONE,
                Clock.systemUTC())).isNotNull();
    }
}
