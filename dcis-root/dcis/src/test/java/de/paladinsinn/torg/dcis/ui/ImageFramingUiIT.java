/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * FIXME: theFramingIsSavedWithTheOriginalImage fails sporadically, cause unknown.
 *
 * Seen once, on 2026-12-29 in the first attempt of the GitHub run 52522481655 (workflow "SonarQube Cloud", commit
 * 18b3dde2): the mission had the new image in its original size, but framing_mode and all crop columns of torg_image
 * were null instead of FRAME with the frame of the test.
 *
 * Not reproduced locally in about 320 repetitions, with the CPU of the browser throttled up to eight times and under
 * full load of the machine.
 *
 * Places that lose a framing without a message, so the cause may be a real error and not only the test:
 * - ImageFramingForm.read returns no framing if the form sends no mode or an invalid frame.
 * - ImageService.frame does nothing if it does not find the image.
 * If it happens again, log in both places and record the values that the form sends.
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.FilePayload;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static de.paladinsinn.torg.core.test.ui.UiDevice.PHONE;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The framing of the shared image field in a real browser (ADR-042, ADR-058, concept {@code accessability.adoc}): the
 * radio group of the modes, the focal point moved with the keyboard and announced, the frame of Cropper.js set through
 * the number inputs, and the framing saved with the form while the image stays the original. The title image of the
 * synthetic mission is restored after each test.
 */
class ImageFramingUiIT extends DcisUiTestSupport {
    private static final String LIVE = "#dcis-live";
    private static final String EDIT = "/missions/" + DcisUiData.MISSION + "/edit";
    private static final byte[] PNG = syntheticPng();

    @Autowired
    private JdbcTemplate jdbc;

    /** A synthetic PNG image of 400 by 300 pixels with two coloured halves. */
    private static byte[] syntheticPng() {
        BufferedImage image = new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.DARK_GRAY);
        graphics.fillRect(0, 0, 200, 300);
        graphics.setColor(Color.ORANGE);
        graphics.fillRect(200, 0, 200, 300);
        graphics.dispose();
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String imageBefore;

    @BeforeEach
    void rememberImage() {
        imageBefore = jdbc.queryForObject("select image_url from dcis_mission where id = ?", String.class,
                DcisUiData.MISSION);
    }

    @AfterEach
    void restoreImage() {
        String after = jdbc.queryForObject("select image_url from dcis_mission where id = ?", String.class,
                DcisUiData.MISSION);
        jdbc.update("update dcis_mission set image_url = ? where id = ?", imageBefore, DcisUiData.MISSION);
        if (after != null && after.startsWith("/images/") && !after.equals(imageBefore)) {
            jdbc.update("delete from torg_image where id = cast(? as uuid)", after.substring("/images/".length()));
        }
    }

    private Page withChosenImage() {
        Page page = open(DcisPersonas.ORGA, DESKTOP, EDIT);
        page.locator("#f-image-file").setInputFiles(new FilePayload("title.png", "image/png", PNG));
        assertThat(page.locator("#f-image-framing")).isVisible();
        return page;
    }

    @Test
    void theFocalPointIsTheDefaultAndMovesWithTheKeyboard() {
        Page page = withChosenImage();

        assertThat(page.locator("#f-image-mode-focal")).isChecked();
        assertThat(page.locator("#f-image-focal-x")).isEnabled();
        var marker = page.locator("#f-image-stage [data-framing-marker]");
        assertThat(marker).isVisible();
        marker.focus();
        page.keyboard().press("ArrowRight");
        page.keyboard().press("ArrowRight");
        page.keyboard().press("Shift+ArrowDown");

        assertThat(page.locator("#f-image-focal-x")).hasValue("52");
        assertThat(page.locator("#f-image-focal-y")).hasValue("60");
        assertThat(marker).hasAttribute("aria-label", "Focal point at 52 % from the left and 60 % from the top."
                + " Move it with the arrow keys.");
        assertThat(page.locator(LIVE)).hasText("Focal point at 52 % from the left and 60 % from the top."
                + " Move it with the arrow keys.");
    }

    @Test
    void theModesSwitchWithTheKeyboardAndTheFrameFollowsTheNumberInputs() {
        Page page = withChosenImage();
        page.locator("#f-image-focal-x").fill("30");

        page.locator("#f-image-mode-focal").focus();
        page.keyboard().press("ArrowRight");

        assertThat(page.locator("#f-image-mode-frame")).isChecked();
        assertThat(page.locator(LIVE)).hasText("Frame chosen.");
        assertThat(page.locator("#f-image-stage cropper-canvas")).isAttached();
        assertThat(page.locator("#f-image-crop-width")).hasValue("80");
        page.locator("#f-image-crop-x").fill("5");
        page.locator("#f-image-crop-width").fill("50");
        page.waitForFunction("() => Math.abs(document.querySelector('#f-image-stage cropper-selection').x"
                + " - 0.05 * document.querySelector('#f-image-stage cropper-canvas').getBoundingClientRect().width) < 2");
        // The keyboard control of Cropper.js is off unless the selection has the focus.
        assertThat(page.locator("#f-image-stage cropper-selection")).not().hasAttribute("keyboard", "");
        // Switching back keeps the focal point.
        page.locator("#f-image-mode-focal").check();
        assertThat(page.locator("#f-image-focal-x")).hasValue("30");
    }

    @Test
    void theFramingIsSavedWithTheOriginalImage() {
        Page page = withChosenImage();
        page.locator("#f-image-mode-frame").check();
        assertThat(page.locator("#f-image-stage cropper-canvas")).isAttached();
        page.locator("#f-image-crop-x").fill("10");
        page.locator("#f-image-crop-y").fill("20");
        page.locator("#f-image-crop-width").fill("40");
        page.locator("#f-image-crop-height").fill("30");

        page.locator("form[enctype='multipart/form-data'] button[type='submit']").click();
        page.waitForURL(url -> !url.endsWith("/edit"));

        String url = jdbc.queryForObject("select image_url from dcis_mission where id = ?", String.class,
                DcisUiData.MISSION);
        assertThat(url).startsWith("/images/");
        Map<String, Object> row = jdbc.queryForMap("select framing_mode, crop_x, crop_y, crop_width, crop_height,"
                + " size_bytes from torg_image where id = cast(? as uuid)", url.substring("/images/".length()));
        assertThat(row).containsEntry("framing_mode", "FRAME").containsEntry("size_bytes", (long) PNG.length);
        assertThat((Double) row.get("crop_x")).isCloseTo(0.1, org.assertj.core.data.Offset.offset(1e-6));
        assertThat((Double) row.get("crop_height")).isCloseTo(0.3, org.assertj.core.data.Offset.offset(1e-6));
    }

    @Test
    void theFramingFitsOnAPhone() {
        Page page = open(DcisPersonas.ORGA, PHONE, EDIT);
        page.locator("#f-image-file").setInputFiles(new FilePayload("title.png", "image/png", PNG));
        page.locator("#f-image-mode-frame").check();
        assertThat(page.locator("#f-image-stage cropper-canvas")).isAttached();

        LayoutRules.assertNoHorizontalOverflow(page);
        LayoutRules.assertInsideViewport(page.locator("#f-image-crop-height"));
    }
}
