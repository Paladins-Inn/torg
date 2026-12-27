/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.FactionImageStorePort;
import de.paladinsinn.torg.dcis.support.ImageCallers;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;
import java.util.UUID;

/**
 * Stores the images of the factions in the shared image function (ADR-042). The use case has checked type, size, and
 * shape already; the image function checks type and size once more. Only {@code ORGA} and {@code ADMIN} change faction
 * images, so a replaced image is deleted as a privileged user.
 */
@Slf4j
@RequiredArgsConstructor
public class ImageBackedFactionImageStore implements FactionImageStorePort {
    @NonNull
    private final ImageCommand images;
    @NonNull
    private final ImageQuery query;

    @Override
    public UUID store(final byte[] data, final OperativeCaller uploader) {
        UUID id = images.upload(data, ImageCallers.of(uploader, true)).getId();
        log.debug("Faction image stored. image={}, uploader={}", id, uploader.logId());
        return id;
    }

    @Override
    public Optional<StoredImage> find(final UUID id, final OperativeCaller caller) {
        return query.findById(id).map(image -> new StoredImage(ImageCallers.of(caller, false)
                .owns(image.getOwner()), image.getData()));
    }

    @Override
    public void delete(final UUID id, final OperativeCaller caller) {
        images.delete(id, ImageCallers.of(caller, true));
        log.debug("Faction image deleted. image={}, caller={}", id, caller.logId());
    }
}
