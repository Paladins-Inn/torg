/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImagePolicy;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

/** Use cases for images (ADR-042). Content type and checksum are computed here, never taken from the client. */
public class ImageService implements ImageCommand, ImageQuery {
    private final ImagePersistencePort persistence;
    private final ImagePolicy policy;
    private final Clock clock;

    public ImageService(ImagePersistencePort persistence, ImagePolicy policy, Clock clock) {
        this.persistence = persistence;
        this.policy = policy;
        this.clock = clock;
    }

    @Override
    public Image upload(byte[] data, ImageCaller caller) {
        var violations = policy.violations(data);
        if (!violations.isEmpty()) {
            throw new InvalidImageException(violations);
        }
        var contentType = policy.detectContentType(data).orElseThrow();
        return persistence.save(Image.builder()
                .id(UUID.randomUUID())
                .owner(caller.name())
                .contentType(contentType)
                .size(data.length)
                .sha256(sha256(data))
                .created(OffsetDateTime.now(clock))
                .data(data.clone())
                .build());
    }

    @Override
    public void delete(UUID id, ImageCaller caller) {
        persistence.findById(id).ifPresent(image -> {
            if (!caller.privileged() && !image.getOwner().equals(caller.name())) {
                throw new ImageAccessDeniedException("Only the owner or a privileged user may delete an image.");
            }
            persistence.deleteById(id);
        });
    }

    @Override
    public Optional<Image> findById(UUID id) {
        return persistence.findById(id);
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
