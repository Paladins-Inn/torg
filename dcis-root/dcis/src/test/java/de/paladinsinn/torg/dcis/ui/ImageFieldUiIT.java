/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.FilePayload;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.dcis.DecisionPointTestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Base64;
import java.util.UUID;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static de.paladinsinn.torg.core.test.ui.UiDevice.PHONE;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.HOME;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.SEED_FROM;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.SEED_TO;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The shared image field of {@code torg-content} in the DCIS in a real browser (ADR-042, ADR-058, concept
 * {@code accessability.adoc}): a file dropped on the field, a pasted image, an image address dragged from another tab,
 * the upload with the keyboard, the hints and errors at the file input, and the layout on a phone. The decision points
 * are synthetic and removed after each test, with their uploaded images.
 */
class ImageFieldUiIT extends DcisUiTestSupport {
    /** A synthetic PNG image of one pixel. */
    static final String PNG_BASE64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8DwHwAFBQIAX8jx0gAAAABJRU5ErkJggg==";
    private static final String LIVE = "#dcis-live";
    private static final String FILE = "#f-image-file";
    private static final String DROP = "#f-image-drop";
    /** Builds a DataTransfer in the page with a file (name, type, base64 content) or an address. */
    private static final String TRANSFER = "([name, type, base64, uri]) => { const dt = new DataTransfer();"
            + " if (name) { const bytes = Uint8Array.from(atob(base64), c => c.charCodeAt(0));"
            + " dt.items.add(new File([bytes], name, {type})); }"
            + " if (uri) { dt.setData('text/uri-list', uri); } return dt; }";

    @Autowired
    private JdbcTemplate jdbc;

    private DecisionPointTestData data;

    @BeforeEach
    void setUp() {
        data = new DecisionPointTestData(jdbc);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from torg_image where id in (select image_id from dcis_decision_point"
                + " where name like 'SYN-UI image%' and image_id is not null)");
        data.cleanUp();
    }

    private Page editForm(final String name) {
        UUID point = data.insert(name, SEED_FROM, SEED_TO, false, HOME);
        return open(DcisPersonas.ORGA, DESKTOP, "/history/" + point + "/edit");
    }

    private static void drop(final Page page, final String target, final String name, final String type,
                             final String base64, final String uri) {
        var transfer = page.evaluateHandle(TRANSFER, new Object[]{name, type, base64, uri});
        page.locator(target).dispatchEvent("dragover", java.util.Map.of("dataTransfer", transfer));
        page.locator(target).dispatchEvent("drop", java.util.Map.of("dataTransfer", transfer));
    }

    @Test
    void aDroppedFileFillsTheFileInputShowsThePreviewAndIsAnnounced() {
        Page page = editForm("SYN-UI image drop");

        assertThat(page.locator(DROP)).isVisible();
        assertThat(page.locator(FILE)).hasAttribute("aria-describedby", java.util.regex.Pattern.compile("f-image-drop"));
        drop(page, DROP, "drop.png", "image/png", PNG_BASE64, null);

        assertThat((Integer) page.evaluate("() => document.querySelector('#f-image-file').files.length")).isEqualTo(1);
        assertThat(page.locator("#f-image-preview img")).hasAttribute("src", java.util.regex.Pattern.compile("^blob:"));
        assertThat(page.locator("#f-image-preview img")).hasAttribute("alt", "Preview of the chosen image");
        assertThat(page.locator(LIVE)).hasText("Image chosen: drop.png");
    }

    @Test
    void aPastedImageFillsTheFileInput() {
        Page page = editForm("SYN-UI image paste");
        page.locator(FILE).focus();

        page.evaluate("([base64]) => { const dt = new DataTransfer();"
                + " const bytes = Uint8Array.from(atob(base64), c => c.charCodeAt(0));"
                + " dt.items.add(new File([bytes], 'pasted.png', {type: 'image/png'}));"
                + " document.activeElement.dispatchEvent(new ClipboardEvent('paste',"
                + " {clipboardData: dt, bubbles: true, cancelable: true})); }", new Object[]{PNG_BASE64});

        assertThat((String) page.evaluate("() => document.querySelector('#f-image-file').files[0].name"))
                .isEqualTo("pasted.png");
        assertThat(page.locator(LIVE)).hasText("Image chosen: pasted.png");
    }

    @Test
    void anImageAddressFromAnotherTabFillsTheUrlInputWhereTheFieldOffersIt() {
        Page page = open(DcisPersonas.ORGA, DESKTOP, "/missions/new");

        drop(page, DROP, null, null, null, "https://images.example.org/title.png");

        assertThat(page.locator("#f-image-url")).hasValue("https://images.example.org/title.png");
        assertThat(page.locator(LIVE)).hasText("Image address inserted.");

        // The decision point takes stored images only, so an address is no image there.
        Page point = editForm("SYN-UI image address");
        drop(point, DROP, null, null, null, "https://images.example.org/title.png");
        assertThat(point.locator("#f-image-url")).hasValue("");
        assertThat(point.locator(LIVE)).hasText("The dropped or pasted content contains no image.");
    }

    @Test
    void aWrongFileGetsAHintAtTheFileInputAndTheServerErrorStandsThere() {
        Page page = editForm("SYN-UI image error");

        drop(page, DROP, "notes.txt", "text/plain", Base64.getEncoder().encodeToString("SYN".getBytes()), null);

        Locator file = page.locator(FILE);
        assertThat(page.locator("#f-image-client-error")).isVisible();
        assertThat(page.locator("#f-image-client-error")).containsText("notes.txt");
        assertThat(file).hasAttribute("aria-invalid", "true");
        assertThat(file).hasAttribute("aria-describedby", java.util.regex.Pattern.compile("f-image-client-error"));

        // The server checks again: the text file is refused, and the error stands at the field.
        page.locator("form[enctype='multipart/form-data'] button[type='submit']").click();
        assertThat(page.locator("#f-image-error")).isVisible();
        assertThat(page.locator(FILE)).hasAttribute("aria-invalid", "true");
        assertThat(page.locator(FILE)).hasAttribute("aria-describedby", java.util.regex.Pattern.compile("f-image-error"));
    }

    @Test
    void theKeyboardReachesTheFileInputAndTheFormSavesTheImage() {
        UUID point = data.insert("SYN-UI image keyboard", SEED_FROM, SEED_TO, false, HOME);
        Page page = open(DcisPersonas.ORGA, DESKTOP, "/history/" + point + "/edit");

        page.locator("#f-long-text").focus();
        page.keyboard().press("Tab");
        assertThat((String) page.evaluate("() => document.activeElement.id")).isEqualTo("f-image-file");
        // The dialog of the operating system is outside the page; Playwright hands the file to the focused input.
        page.locator(FILE).setInputFiles(new FilePayload("keyboard.png", "image/png",
                Base64.getDecoder().decode(PNG_BASE64)));
        page.locator("form[enctype='multipart/form-data'] button[type='submit']").focus();
        page.keyboard().press("Enter");
        page.waitForURL(url -> !url.endsWith("/edit"));

        assertThat(jdbc.queryForObject("select image_id from dcis_decision_point where id = ?", UUID.class, point))
                .isNotNull();
    }

    @Test
    void theFieldFitsOnAPhone() {
        UUID point = data.insert("SYN-UI image phone", SEED_FROM, SEED_TO, false, HOME);
        Page page = open(DcisPersonas.ORGA, PHONE, "/history/" + point + "/edit");

        assertThat(page.locator(DROP)).isVisible();
        LayoutRules.assertNoHorizontalOverflow(page);
        LayoutRules.assertInsideViewport(page.locator(FILE));
    }
}
