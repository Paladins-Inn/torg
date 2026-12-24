/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.adapter.out.asset;

import de.paladinsinn.torg.codex.application.port.out.GatedAssetPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Reads gated publication assets through the Spring {@link ResourceLoader} below the base location
 * {@code torg.codex.gated.location} (ADR-046): {@code classpath:gated/} by default, {@code file:/data/gated/} in the
 * cluster, where the data image {@code codex-data-closed} is mounted. Only readable files count as existing. A path
 * that could leave the base location is rejected.
 */
@Component
public class ResourceLoaderGatedAssetAdapter implements GatedAssetPort {

    // Every segment starts with a letter or a digit, so "." and ".." never match; no empty segment, no leading slash.
    private static final Pattern ASSET_PATH =
            Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_.-]*+(?:/[A-Za-z0-9][A-Za-z0-9_.-]*+)*+$");

    private final ResourceLoader resourceLoader;
    private final String location;

    /**
     * Creates the adapter.
     *
     * @param resourceLoader the resource loader of the application context
     * @param location       the base location, a Spring resource location; a missing trailing slash is added
     */
    public ResourceLoaderGatedAssetAdapter(
            final ResourceLoader resourceLoader,
            @Value("${torg.codex.gated.location:classpath:gated/}") final String location) {
        this.resourceLoader = resourceLoader;
        this.location = location.endsWith("/") ? location : location + "/";
    }

    @Override
    public boolean exists(final String assetPath) {
        Resource resource = resolve(assetPath);
        return resource.exists() && resource.isReadable();
    }

    @Override
    public Optional<byte[]> read(final String assetPath) {
        Resource resource = resolve(assetPath);
        if (!resource.exists() || !resource.isReadable()) {
            return Optional.empty();
        }
        try {
            return Optional.of(resource.getContentAsByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read gated asset: " + assetPath, e);
        }
    }

    private Resource resolve(final String assetPath) {
        if (assetPath == null || !ASSET_PATH.matcher(assetPath).matches()) {
            throw new IllegalArgumentException("Gated asset path outside the base location: " + assetPath);
        }
        return resourceLoader.getResource(location + assetPath);
    }
}
