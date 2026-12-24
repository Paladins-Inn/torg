/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.api.adapter.out.asset;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.DefaultResourceLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The gated asset adapter reads assets through the resource loader below its base location (ADR-046): only readable
 * files count as existing, a missing path or a directory reads as empty, a file that cannot be opened fails loudly
 * instead of yielding an incomplete archive, and a path that could leave the base location is rejected. The class
 * path location reads the test fixtures under {@code src/test/resources/gated/**}; the file location reads a
 * temporary directory, as the cluster reads the mounted data image.
 */
class ResourceLoaderGatedAssetAdapterTest {

    private static final String CLASSPATH_LOCATION = "classpath:gated/";
    private static final String CARD = "deck-magic-items/items/test-asset.webp";
    private static final String DIRECTORY = "deck-magic-items/items";
    private static final String MISSING = "deck-magic-items/items/missing.webp";
    private static final String BROKEN = "deck-broken/broken.webp";

    private final ResourceLoaderGatedAssetAdapter adapter =
            new ResourceLoaderGatedAssetAdapter(new DefaultResourceLoader(), CLASSPATH_LOCATION);

    @Test
    void onlyReadableFilesExist() {
        assertThat(adapter.exists(CARD)).isTrue();
        assertThat(adapter.exists(DIRECTORY)).isFalse();
        assertThat(adapter.exists(MISSING)).isFalse();
    }

    @Test
    void readReturnsTheBytesOfAReadableFile() throws IOException {
        byte[] expected = new ClassPathResource("gated/" + CARD).getContentAsByteArray();

        assertThat(adapter.read(CARD)).hasValueSatisfying(bytes -> assertThat(bytes).isEqualTo(expected));
    }

    @Test
    void readOfAMissingPathOrADirectoryIsEmpty() {
        assertThat(adapter.read(MISSING)).isEmpty();
        assertThat(adapter.read(DIRECTORY)).isEmpty();
    }

    @Test
    void aFileLocationReadsTheMountedDirectoryAndAddsAMissingTrailingSlash(@TempDir final Path root)
            throws IOException {
        Path card = root.resolve("deck-core/decks/aysle-cosm/01.webp");
        Files.createDirectories(card.getParent());
        Files.write(card, new byte[]{1, 2, 3});
        String location = root.toUri().toString().replaceAll("/$", "");
        ResourceLoaderGatedAssetAdapter fileAdapter =
                new ResourceLoaderGatedAssetAdapter(new DefaultResourceLoader(), location);

        assertThat(fileAdapter.exists("deck-core/decks/aysle-cosm/01.webp")).isTrue();
        assertThat(fileAdapter.read("deck-core/decks/aysle-cosm/01.webp"))
                .hasValueSatisfying(bytes -> assertThat(bytes).containsExactly(1, 2, 3));
        assertThat(fileAdapter.exists("deck-core/decks/aysle-cosm")).isFalse();
        assertThat(fileAdapter.read("deck-core/decks/aysle-cosm/02.webp")).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "/deck-core/01.webp", "../secret.webp", "deck-core/../../secret.webp",
            "deck-core/./01.webp", "deck-core//01.webp", "deck-core/.hidden", "deck-core\\01.webp",
            "file:/etc/passwd", "deck-core/01.webp/"})
    void aPathThatCouldLeaveTheBaseLocationIsRejected(final String path) {
        assertThatThrownBy(() -> adapter.exists(path))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Gated asset path outside the base location: " + path);
        assertThatThrownBy(() -> adapter.read(path)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aFileThatCannotBeOpenedFailsWithItsPath() {
        ClassLoader original = Thread.currentThread().getContextClassLoader();
        Thread.currentThread().setContextClassLoader(new UnopenableEntryClassLoader(original, "gated/" + BROKEN));
        try {
            ResourceLoaderGatedAssetAdapter brokenAdapter =
                    new ResourceLoaderGatedAssetAdapter(new DefaultResourceLoader(), CLASSPATH_LOCATION);

            assertThat(brokenAdapter.exists(BROKEN)).isTrue();
            assertThatThrownBy(() -> brokenAdapter.read(BROKEN))
                    .isInstanceOf(UncheckedIOException.class)
                    .hasMessage("Unable to read gated asset: " + BROKEN)
                    .hasCauseInstanceOf(IOException.class);
        } finally {
            Thread.currentThread().setContextClassLoader(original);
        }
    }

    /** Resolves one resource name to a non-empty entry whose stream cannot be opened; delegates every other name. */
    private static final class UnopenableEntryClassLoader extends ClassLoader {
        private final String name;

        UnopenableEntryClassLoader(final ClassLoader parent, final String name) {
            super(parent);
            this.name = name;
        }

        @Override
        public URL getResource(final String resourceName) {
            if (!name.equals(resourceName)) {
                return super.getResource(resourceName);
            }
            try {
                return URL.of(URI.create("unopenable:/" + resourceName), new URLStreamHandler() {
                    @Override
                    protected URLConnection openConnection(final URL url) {
                        return new URLConnection(url) {
                            @Override
                            public void connect() {
                                connected = true;
                            }

                            @Override
                            public long getContentLengthLong() {
                                return 42L;
                            }

                            @Override
                            public InputStream getInputStream() throws IOException {
                                throw new IOException("stream unavailable");
                            }
                        };
                    }
                });
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
