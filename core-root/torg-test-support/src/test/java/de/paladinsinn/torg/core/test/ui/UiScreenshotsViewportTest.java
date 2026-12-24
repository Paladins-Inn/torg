/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.microsoft.playwright.Page;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/** The capture mode and the palette reduction of {@link UiScreenshots}, without a browser. */
class UiScreenshotsViewportTest {
    @TempDir
    Path target;

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void onlyTheDesktopCapturesTheFullPage(UiDevice device) throws IOException {
        AtomicReference<Boolean> fullPage = new AtomicReference<>();
        Page page = (Page) Proxy.newProxyInstance(Page.class.getClassLoader(), new Class<?>[]{Page.class},
                (proxy, method, args) -> {
                    Page.ScreenshotOptions options = (Page.ScreenshotOptions) args[0];
                    fullPage.set(options.fullPage);
                    try {
                        // Like Playwright, the stub creates the parent directories.
                        java.nio.file.Files.createDirectories(options.path.getParent());
                        BufferedImage image = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
                        image.setRGB(1, 1, 0xCC3300);
                        image.setRGB(2, 2, 0x0033CC);
                        ImageIO.write(image, "png", options.path.toFile());
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    return new byte[0];
                });

        Optional<Path> written = new UiScreenshots(Optional.of(target))
                .capture(page, "dcis", "operatives", "list", "handler", device);

        assertThat(fullPage.get()).isEqualTo(device == UiDevice.DESKTOP);
        assertThat(UiScreenshots.fullPage(device)).isEqualTo(device == UiDevice.DESKTOP);
        // The file is reduced to a palette after the capture.
        assertThat(ImageIO.read(written.orElseThrow().toFile()).getColorModel()).isInstanceOf(IndexColorModel.class);
    }
}
