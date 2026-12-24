/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.api.adapter.out.asset.ResourceLoaderGatedAssetAdapter;
import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * An owned asset path that exists at the gated asset location but cannot be read (for example a directory or an empty entry)
 * is answered like a missing asset with {@code 404} (ADR-031). The class-path entry is simulated by a class loader
 * that resolves exactly one name to an empty resource.
 */
class GatedResourceUnreadableAssetTest {

    private static final String ASSET = "gated/core-rulebook/empty-entry.webp";

    @Test
    void anOwnedButUnreadableAssetIsNotFound() {
        CallerProductsPort callerProducts = () -> OwnedProducts.of(Set.of());
        ClassLoader original = Thread.currentThread().getContextClassLoader();
        Thread.currentThread().setContextClassLoader(new SingleEmptyEntryClassLoader(original, ASSET));
        try {
            GatedResourceController controller = new GatedResourceController(callerProducts,
                    new ResourceLoaderGatedAssetAdapter(new DefaultResourceLoader(), "classpath:gated/"));
            ResponseEntity<byte[]> response = controller.serveGatedAsset("core-rulebook", "/empty-entry.webp");

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(response.getBody()).isNull();
        } finally {
            Thread.currentThread().setContextClassLoader(original);
        }
    }

    /** Resolves one resource name to an entry with zero content length; delegates every other name. */
    private static final class SingleEmptyEntryClassLoader extends ClassLoader {
        private final String name;

        SingleEmptyEntryClassLoader(final ClassLoader parent, final String name) {
            super(parent);
            this.name = name;
        }

        @Override
        public URL getResource(final String resourceName) {
            if (!name.equals(resourceName)) {
                return super.getResource(resourceName);
            }
            try {
                return URL.of(URI.create("emptyentry:/" + resourceName), new URLStreamHandler() {
                    @Override
                    protected URLConnection openConnection(final URL url) {
                        return new URLConnection(url) {
                            @Override
                            public void connect() {
                                connected = true;
                            }

                            @Override
                            public long getContentLengthLong() {
                                return 0L;
                            }

                            @Override
                            public InputStream getInputStream() {
                                return InputStream.nullInputStream();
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
