/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.FilePayload;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import de.paladinsinn.torg.core.test.ui.UiScreenshots;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The images of a faction on its edit page (ADR-025, ADR-042, ADR-058): the texts and the images share one form, the
 * images stand beside the texts on a wide screen and below them on a narrow one, one Save stores both, a refused form
 * keeps the texts and says that the files are lost, and the preview stores nothing.
 */
class EditorialFactionImagesUiIT extends CodexUiTestSupport {
    private static final Persona EDITOR = CodexPersonas.editor("faction-images", "core-rulebook");
    private static final String NAME = "SYN-UI images faction";
    private static final String SYSTEM_NAME = "SYN-UI system name";

    @Autowired
    private JdbcTemplate jdbc;

    private final UiScreenshots screenshots = UiScreenshots.fromSystemProperty();

    @BeforeEach
    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM torg_editorial_audit WHERE target_category = 'faction'");
        jdbc.update("DELETE FROM torg_faction WHERE name = ?", NAME);
    }

    private static byte[] png(final int width, final int height) throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", bytes);
        return bytes.toByteArray();
    }

    private long images() {
        return jdbc.queryForObject("SELECT count(*) FROM torg_image", Long.class);
    }

    /** Creates the faction and opens its edit page. */
    private Page edit(final UiDevice device) {
        String slug = "syn-ui-images-" + device.name().toLowerCase(Locale.ROOT);
        Page page = open(EDITOR, device, "/admin/catalog/factions/new");
        page.waitForFunction("() => document.readyState === 'complete' && window.htmx"
                + " && document.getElementById('field-publications').tomselect"
                + " && document.getElementById('field-text').editorialEditor");
        page.fill("#field-name", NAME);
        page.fill("#field-slug", slug);
        page.click("#editorial-save");
        page.waitForSelector("#image-logo-file");
        return page;
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theImagesStandBesideTheTextsOnAWideScreenAndBelowThemOnANarrowOne(final UiDevice device) {
        Page page = edit(device);

        var texts = page.locator("#editorial-form .col-lg-8").boundingBox();
        var images = page.locator("#editorial-image-column").boundingBox();
        if (device == UiDevice.DESKTOP) {
            assertThat(images.x).as("the images stand right of the texts").isGreaterThan(texts.x + texts.width - 1);
            assertThat(images.width).as("the ratio of the columns is 2:1").isBetween(texts.width * 0.4, texts.width * 0.6);
        } else {
            assertThat(images.y).as("the images follow the texts").isGreaterThanOrEqualTo(texts.y + texts.height - 1);
        }
        for (String id : List.of("logo", "favicon", "icon")) {
            LayoutRules.assertVisible(page.locator("#image-" + id + "-file"));
            LayoutRules.assertInsideViewport(page.locator("#field-" + id));
        }
        assertThat(page.locator("#editorial-images, a:has-text('Change the images')").count()).isZero();
        LayoutRules.assertNoHorizontalOverflow(page);
        screenshots.capture(page, "codex", "factions", "edit-images", "editor", device);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void oneSaveStoresTheChangedTextAndTheNewImageAndOneSaveRemovesIt(final UiDevice device) throws Exception {
        Page page = edit(device);

        page.fill("#field-systemName", SYSTEM_NAME);
        page.setInputFiles("#image-logo-file", new FilePayload("logo.png", "image/png", png(16, 16)));
        page.click("#editorial-save");
        page.waitForSelector("#image-logo-preview img");
        assertThat(page.inputValue("#field-systemName")).isEqualTo(SYSTEM_NAME);
        assertThat(page.getAttribute("#image-logo-preview img", "alt")).isEqualTo("Logo of " + NAME);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_editorial_audit WHERE target_category = 'faction'",
                Long.class)).as("one change for the text and the image").isEqualTo(2L);

        page.fill("#field-systemName", SYSTEM_NAME + " 2");
        page.check("#image-logo-remove");
        page.click("#editorial-save");
        page.waitForSelector("#image-logo-preview i.bi-image");
        assertThat(page.inputValue("#field-systemName")).isEqualTo(SYSTEM_NAME + " 2");
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aRefusedFormKeepsTheTextsNamesTheFilesAndFocusesTheFailedField(final UiDevice device) throws Exception {
        Page page = edit(device);
        long before = images();

        page.fill("#field-systemName", SYSTEM_NAME);
        page.setInputFiles("#image-favicon-file", new FilePayload("favicon.png", "image/png", png(16, 8)));
        page.click("#editorial-save");
        page.waitForSelector("#editorial-error-summary");

        assertThat(page.inputValue("#field-systemName")).isEqualTo(SYSTEM_NAME);
        assertThat(page.textContent("#editorial-error-summary"))
                .contains("Your browser cannot keep the chosen image files. Choose them again.");
        assertThat(page.textContent("#image-favicon-error")).contains("The favicon must be a square PNG image.");
        assertThat(images()).as("a refused form stores no upload").isEqualTo(before);
        assertThat(page.evaluate("() => document.activeElement.id")).isEqualTo("editorial-error-summary");
        page.click("a[data-error-field='field-favicon']");
        assertThat(page.evaluate("() => document.activeElement.id")).isEqualTo("image-favicon-file");
        LayoutRules.assertNoHorizontalOverflow(page);
        screenshots.capture(page, "codex", "factions", "edit-images-refused", "editor", device);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void thePreviewUploadsAndStoresNoFileAndTheWarningAboutUnsavedChangesCoversTheFiles(final UiDevice device)
            throws Exception {
        Page page = edit(device);
        long before = images();
        List<String> previews = new ArrayList<>();
        page.onRequest(request -> {
            if (request.url().contains("/preview")) {
                previews.add(request.headerValue("content-type") + "|" + request.postData());
            }
        });

        page.setInputFiles("#image-logo-file", new FilePayload("logo.png", "image/png", png(16, 16)));
        page.click("#editorial-preview-button");
        page.waitForFunction("() => document.getElementById('editorial-preview').textContent.trim().length > 0"
                + " && !document.getElementById('editorial-preview').textContent.includes('Use Preview')");

        assertThat(previews).hasSize(1);
        assertThat(previews.getFirst()).startsWith("application/x-www-form-urlencoded").doesNotContain("PNG");
        assertThat(images()).isEqualTo(before);

        // The chosen file counts as an unsaved change: the link to discard asks first.
        List<String> dialogs = new ArrayList<>();
        page.onDialog(dialog -> {
            dialogs.add(dialog.message());
            dialog.dismiss();
        });
        Locator discard = page.locator("#editorial-discard");
        discard.click();
        assertThat(dialogs).containsExactly("Discard your unsaved changes?");
        assertThat(page.inputValue("#field-name")).isEqualTo(NAME);
    }
}
