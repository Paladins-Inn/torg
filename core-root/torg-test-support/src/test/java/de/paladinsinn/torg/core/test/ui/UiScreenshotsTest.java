/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class UiScreenshotsTest {
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
    private static final String PROPERTY = "torg.ui.screenshots.dir";

    @TempDir
    Path target;

    @Test
    void writesNothingWithoutTargetDirectory() throws IOException {
        Optional<Path> written = new UiScreenshots(Optional.empty())
                .capture(null, "dcis", "operatives", "list", "handler", UiDevice.PHONE);

        assertThat(written).isEmpty();
        try (var files = Files.list(target)) {
            assertThat(files).isEmpty();
        }
    }

    @Test
    void fromSystemPropertyReadsTheDirectory() {
        // A page without a browser: the screenshot itself is the subject of writesThePathOfTheHierarchy.
        Page page = (Page) Proxy.newProxyInstance(Page.class.getClassLoader(), new Class<?>[]{Page.class},
                (proxy, method, args) -> null);
        String previous = System.getProperty(PROPERTY);
        try {
            System.clearProperty(PROPERTY);
            assertThat(UiScreenshots.fromSystemProperty()
                    .capture(page, "dcis", "operatives", "list", "handler", UiDevice.PHONE)).isEmpty();

            System.setProperty(PROPERTY, target.toString());
            assertThat(UiScreenshots.fromSystemProperty()
                    .capture(page, "dcis", "operatives", "list", "handler", UiDevice.PHONE))
                    .contains(target.resolve("dcis/operatives/list-handler-phone.png"));
        } finally {
            if (previous == null) {
                System.clearProperty(PROPERTY);
            } else {
                System.setProperty(PROPERTY, previous);
            }
        }
    }

    @Nested
    @UiTest
    class InTheBrowser {
        @Test
        void writesThePathOfTheHierarchy() throws IOException {
            try (var server = new FixtureServer();
                 BrowserContext context = UiBrowser.shared().newContext(UiDevice.PHONE)) {
                Page page = context.newPage();
                page.navigate(server.url("fits.html"));

                Optional<Path> written = new UiScreenshots(Optional.of(target))
                        .capture(page, "dcis", "operatives", "list", "handler", UiDevice.PHONE);

                Path expected = target.resolve("dcis/operatives/list-handler-phone.png");
                assertThat(written).contains(expected);
                assertThat(expected).isRegularFile();
                assertThat(Files.readAllBytes(expected)).startsWith(PNG_SIGNATURE);
            }
        }
    }
}
