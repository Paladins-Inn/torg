/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.microsoft.playwright.Page;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Writes the screenshots of the UI tests for the user documentation (ADR-058).
 *
 * <p>The Maven profile {@code ui-screenshots} sets the system property {@value #DIRECTORY_PROPERTY} to
 * {@code docs/modules/ROOT/images} of the reactor root. Without a target directory, nothing is written. A screenshot
 * is never asserted.</p>
 */
public final class UiScreenshots {
    /** The system property with the target directory. */
    public static final String DIRECTORY_PROPERTY = "torg.ui.screenshots.dir";

    private final Optional<Path> targetDirectory;

    /**
     * @param targetDirectory the directory below which the screenshots are written; empty writes nothing
     */
    public UiScreenshots(Optional<Path> targetDirectory) {
        this.targetDirectory = targetDirectory;
    }

    /**
     * @return a writer with the target directory of the system property {@value #DIRECTORY_PROPERTY}, or one that
     *         writes nothing when the property is not set
     */
    public static UiScreenshots fromSystemProperty() {
        return new UiScreenshots(Optional.ofNullable(System.getProperty(DIRECTORY_PROPERTY)).map(Path::of));
    }

    /**
     * Writes a full-page screenshot below the target directory, in the directory of the application and in that of
     * the area, as the file {@code <pageName>-<role>-<device id>.png}. Missing parent directories are created.
     *
     * @param page     the rendered page
     * @param app      the application, for example {@code dcis}
     * @param area     the area of the application, for example {@code operatives}
     * @param pageName the page, for example {@code list}
     * @param role     the role of the signed-in persona, for example {@code handler}
     * @param device   the emulated device
     * @return the written file, or empty without a target directory
     */
    public Optional<Path> capture(Page page, String app, String area, String pageName, String role,
                                  UiDevice device) {
        return targetDirectory.map(directory -> write(page, directory.resolve(app).resolve(area)
                .resolve(pageName + "-" + role + "-" + device.id() + ".png")));
    }

    private static Path write(Page page, Path file) {
        page.screenshot(new Page.ScreenshotOptions().setPath(file).setFullPage(true));
        return file;
    }
}
