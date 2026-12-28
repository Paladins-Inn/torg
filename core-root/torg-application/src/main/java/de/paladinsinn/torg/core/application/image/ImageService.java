/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImageDimensions;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;
import lombok.RequiredArgsConstructor;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Use cases for images (ADR-042). Content type and checksum are computed here, never taken from the client. */
@RequiredArgsConstructor
public class ImageService implements ImageCommand, ImageQuery {
    private final ImagePersistencePort persistence;
    private final ImagePolicy policy;
    private final Clock clock;

    @Override
    public Image upload(byte[] data, ImageCaller caller) {
        var violations = policy.violations(data);
        if (!violations.isEmpty()) {
            throw new InvalidImageException(violations);
        }
        var contentType = policy.detectContentType(data).orElseThrow();
        var dimensions = ImageDimensions.of(data);
        return persistence.save(Image.builder()
                .id(UUID.randomUUID())
                .owner(caller.uploadOwner())
                .contentType(contentType)
                .size(data.length)
                .sha256(sha256(data))
                .created(OffsetDateTime.now(clock))
                .data(data.clone())
                .width(dimensions.map(ImageDimensions.Size::width).orElse(null))
                .height(dimensions.map(ImageDimensions.Size::height).orElse(null))
                .build());
    }

    @Override
    public void delete(UUID id, ImageCaller caller) {
        persistence.findById(id).ifPresent(image -> {
            if (!caller.privileged() && !caller.owns(image.getOwner())) {
                throw new ImageAccessDeniedException("Only the owner or a privileged user may delete an image.");
            }
            persistence.deleteById(id);
        });
    }

    @Override
    public void frame(UUID id, ImageFraming framing, ImageCaller caller) {
        persistence.findById(id).ifPresent(image -> {
            if (!caller.privileged() && !caller.owns(image.getOwner())) {
                throw new ImageAccessDeniedException("Only the owner or a privileged user may frame an image.");
            }
            persistence.save(image.toBuilder().framing(framing).build());
        });
    }

    @Override
    public int replaceOwner(final String owner, final String replacement) {
        return persistence.replaceOwner(owner, replacement);
    }

    @Override
    public boolean handOver(final UUID id, final ImageCaller owner, final String newOwner) {
        Optional<Image> owned = persistence.findById(id).filter(image -> owner.owns(image.getOwner()));
        owned.ifPresent(image -> persistence.save(image.toBuilder().owner(newOwner).build()));
        return owned.isPresent();
    }

    @Override
    public Optional<Image> findById(UUID id) {
        return persistence.findById(id);
    }

    @Override
    public Optional<Image> findDetails(UUID id) {
        return persistence.findDetails(id);
    }

    @Override
    public List<Image> findAllDetails(final Collection<UUID> ids) {
        return persistence.findAllDetails(ids);
    }

    static String sha256(byte[] data) {
        return digest("SHA-256", data);
    }

    static String digest(String algorithm, byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Digest algorithm " + algorithm + " is not available", e);
        }
    }
}
