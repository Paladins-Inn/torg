/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.adapter.out.asset;

import de.paladinsinn.torg.codex.application.port.out.DeckAssetPort;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;

/**
 * Reads deck card art from {@code src/main/resources/gated/**} via {@link ClassPathResource}
 * (ADR-032), the same mechanism {@code GatedResourceController} uses for single-image requests.
 */
@Component
public class ClassPathDeckAssetAdapter implements DeckAssetPort {

    @Override
    public boolean exists(final String classpathPath) {
        ClassPathResource resource = new ClassPathResource(classpathPath);
        return resource.exists() && resource.isReadable();
    }

    @Override
    public Optional<byte[]> read(final String classpathPath) {
        ClassPathResource resource = new ClassPathResource(classpathPath);
        if (!resource.exists() || !resource.isReadable()) {
            return Optional.empty();
        }
        try {
            return Optional.of(resource.getContentAsByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read deck asset: " + classpathPath, e);
        }
    }
}
