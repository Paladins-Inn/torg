/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.api.adapter.out.asset;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The deck asset adapter reads card art from the class path (ADR-032): only readable files count as existing, a
 * missing path or a directory reads as empty, and a file that cannot be opened fails loudly instead of yielding an
 * incomplete archive. The test fixtures under {@code src/test/resources/gated/**} are the readable files.
 */
class ClassPathDeckAssetAdapterTest {

    private static final String CARD = "gated/deck-magic-items/items/test-asset.webp";
    private static final String DIRECTORY = "gated/deck-magic-items/items";
    private static final String MISSING = "gated/deck-magic-items/items/missing.webp";
    private static final String BROKEN = "gated/deck-broken/broken.webp";

    private final ClassPathDeckAssetAdapter adapter = new ClassPathDeckAssetAdapter();

    @Test
    void onlyReadableFilesExist() {
        assertThat(adapter.exists(CARD)).isTrue();
        assertThat(adapter.exists(DIRECTORY)).isFalse();
        assertThat(adapter.exists(MISSING)).isFalse();
    }

    @Test
    void readReturnsTheBytesOfAReadableFile() throws IOException {
        byte[] expected = new ClassPathResource(CARD).getContentAsByteArray();

        assertThat(adapter.read(CARD)).hasValueSatisfying(bytes -> assertThat(bytes).isEqualTo(expected));
    }

    @Test
    void readOfAMissingPathOrADirectoryIsEmpty() {
        assertThat(adapter.read(MISSING)).isEmpty();
        assertThat(adapter.read(DIRECTORY)).isEmpty();
    }

    @Test
    void aFileThatCannotBeOpenedFailsWithItsPath() {
        ClassLoader original = Thread.currentThread().getContextClassLoader();
        Thread.currentThread().setContextClassLoader(new UnopenableEntryClassLoader(original, BROKEN));
        try {
            assertThat(adapter.exists(BROKEN)).isTrue();
            assertThatThrownBy(() -> adapter.read(BROKEN))
                    .isInstanceOf(UncheckedIOException.class)
                    .hasMessage("Unable to read deck asset: " + BROKEN)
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
