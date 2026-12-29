/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.FilePayload;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import de.paladinsinn.torg.dcis.DecisionPointTestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.SEED_FROM;
import static de.paladinsinn.torg.dcis.DecisionPointTestData.SEED_TO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

/**
 * The framing of the images in a real browser on all devices (ADR-042, ADR-058): the region of the focal point in the
 * tiles of a list and on a detail page, also at a width of 320 px, which is the width of 1280 px at 400 % zoom, and the
 * framing in the form of a decision point, operated with the keyboard. The data is synthetic and
 * restored after each test.
 */
class FramedImagesUiIT extends DcisUiTestSupport {
    private static final int WIDTH = 400;
    private static final int HEIGHT = 300;
    private static final byte[] PNG = syntheticPng();
    /** The focal point at the right edge, so the box ends where the image ends. */
    private static final ImageFraming RIGHT = ImageFraming.of(ImageFramingMode.FOCAL_POINT, 1, 0.5, null, null, null,
            null);

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ImageCommand images;

    private DecisionPointTestData points;
    private UUID image;

    private static byte[] syntheticPng() {
        BufferedImage picture = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = picture.createGraphics();
        graphics.setColor(new Color(0x2F, 0x5D, 0x8A));
        graphics.fillRect(0, 0, WIDTH, HEIGHT);
        graphics.setColor(Color.ORANGE);
        graphics.fillOval(WIDTH - 160, HEIGHT / 2 - 60, 120, 120);
        graphics.dispose();
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(picture, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @BeforeEach
    void uploadTheImage() {
        ImageCaller caller = new ImageCaller(null, true);
        image = images.upload(PNG, caller).getId();
        images.frame(image, RIGHT, caller);
        points = new DecisionPointTestData(jdbc);
    }

    @AfterEach
    void restore() {
        points.cleanUp();
        jdbc.update("update dcis_operative set portrait_url = null where id = ?", DcisUiData.OPERATIVE_A1);
        jdbc.update("update dcis_mission set image_url = null where id = ?", DcisUiData.MISSION);
        List<UUID> symbols = jdbc.queryForList("select symbol_image_id from dcis_faction where slug = ?"
                + " and symbol_image_id is not null", UUID.class, DcisUiData.FACTION_SLUG);
        jdbc.update("update dcis_faction set symbol_image_id = null, symbol_source_url = null, symbol_alt = null"
                + " where slug = ?", DcisUiData.FACTION_SLUG);
        symbols.forEach(id -> jdbc.update("delete from torg_image where id = ?", id));
        jdbc.update("delete from torg_image where id = ?", image);
    }

    /** The box has the aspect ratio of the use, the image covers it, and the box shows the right edge of the image. */
    private static void assertShowsTheRightEdge(final Locator box, final double aspect) {
        assertThat(box).isVisible();
        box.scrollIntoViewIfNeeded();
        LayoutRules.assertInsideViewport(box);
        List<?> edges = (List<?>) box.evaluate("b => { const i = b.querySelector('img').getBoundingClientRect();"
                + " const r = b.getBoundingClientRect(); return [b.clientWidth / b.clientHeight, r.left - i.left,"
                + " i.right - r.right, r.top - i.top, i.bottom - r.bottom, i.width / i.height]; }");
        double[] values = edges.stream().mapToDouble(value -> ((Number) value).doubleValue()).toArray();
        assertThat(values[0]).as("the aspect ratio of the use").isCloseTo(aspect, offset(0.03));
        assertThat(values[1]).as("the left part of the image is cut").isGreaterThan(-1.5);
        assertThat(values[2]).as("the right edge of the image is shown").isCloseTo(0, offset(1.5));
        assertThat(values[3]).isGreaterThan(-1.5);
        assertThat(values[4]).isGreaterThan(-1.5);
        assertThat(values[5]).as("the image is not distorted").isCloseTo((double) WIDTH / HEIGHT, offset(0.03));
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aListAndADetailPageShowTheRegionOfTheFocalPoint(final UiDevice device) {
        jdbc.update("update dcis_operative set portrait_url = ? where id = ?", "/images/" + image,
                DcisUiData.OPERATIVE_A1);
        jdbc.update("update dcis_mission set image_url = ? where id = ?", "/images/" + image, DcisUiData.MISSION);

        Page list = open(DcisPersonas.HANDLER_A, device, "/operative");
        Locator tile = list.locator("a.dcis-tile[href$='" + DcisUiData.OPERATIVE_A1 + "'] .torg-framed-image");
        assertShowsTheRightEdge(tile, 4.0 / 3);
        assertThat(tile.locator("img")).hasAttribute("alt", "Portrait of " + DcisUiData.OPERATIVE_A1_NAME);
        LayoutRules.assertNoHorizontalOverflow(list);

        list.navigate(url("/operative/" + DcisUiData.OPERATIVE_A1));
        assertShowsTheRightEdge(list.locator(".torg-framed-image.dcis-portrait-large"), 3.0 / 4);

        Page detail = open(DcisPersonas.ORGA, device, "/missions/" + DcisUiData.MISSION);
        Locator title = detail.locator(".torg-framed-image.dcis-title-image");
        assertShowsTheRightEdge(title, 16.0 / 9);
        LayoutRules.assertNoHorizontalOverflow(detail);
        detail.setViewportSize(320, 640);
        assertShowsTheRightEdge(title, 16.0 / 9);
        LayoutRules.assertNoHorizontalOverflow(detail);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theFormOfADecisionPointFramesTheStoredImageWithTheKeyboard(final UiDevice device) {
        UUID point = points.insert("SYN-UI framed point", SEED_FROM, SEED_TO, false, DcisUiData.FACTION_SLUG);
        jdbc.update("update dcis_decision_point set image_id = ? where id = ?", image, point);
        Page page = open(DcisPersonas.ORGA, device, "/history/" + point + "/edit");

        assertThat(page.locator("#f-image-focal-x")).hasValue("100");
        Locator marker = page.locator("#f-image-stage [data-framing-marker]");
        marker.focus();
        page.keyboard().press("Shift+ArrowLeft");
        page.keyboard().press("ArrowUp");
        assertThat(page.locator("#f-image-focal-x")).hasValue("90");
        assertThat(page.locator("#f-image-focal-y")).hasValue("49");
        LayoutRules.assertNoHorizontalOverflow(page);
        LayoutRules.assertInsideViewport(page.locator("#f-image-focal-y"));
        capture(page, "decision-points", "form-image", device);
        page.locator("form[enctype='multipart/form-data'] button[type='submit']").click();
        page.waitForURL("**/history/" + point);

        assertThat(framing(image)).containsEntry("framing_mode", "FOCAL_POINT").containsEntry("focal_x", 0.9)
                .containsEntry("focal_y", 0.49);
        assertThat(page.locator(".torg-framed-image.dcis-title-image img")).isVisible();
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theFormOfADecisionPointFramesTheUploadedImage(final UiDevice device) {
        UUID point = points.insert("SYN-UI framed point", SEED_FROM, SEED_TO, false, DcisUiData.FACTION_SLUG);
        Page page = open(DcisPersonas.ORGA, device, "/history/" + point + "/edit");
        page.locator("#f-image-file").setInputFiles(new FilePayload("image.png", "image/png", PNG));
        page.locator("#f-image-mode-focal").focus();
        page.keyboard().press("ArrowRight");
        assertThat(page.locator("#f-image-mode-frame")).isChecked();
        assertThat(page.locator("#f-image-stage cropper-canvas")).isAttached();
        // The script fills in the default frame a moment after the canvas; typing at that moment would mix both values.
        assertThat(page.locator("#f-image-crop-height")).hasValue("80");
        page.locator("#f-image-crop-x").fill("50");
        page.locator("#f-image-crop-y").fill("25");
        page.locator("#f-image-crop-width").fill("50");
        page.locator("#f-image-crop-height").fill("37.5");
        LayoutRules.assertNoHorizontalOverflow(page);
        LayoutRules.assertInsideViewport(page.locator("#f-image-crop-height"));
        assertTheFrameSurvivesAResize(page);
        page.locator("form[enctype='multipart/form-data'] button[type='submit']").click();
        page.waitForURL("**/history/" + point);

        UUID uploaded = jdbc.queryForObject("select image_id from dcis_decision_point where id = ?", UUID.class, point);
        assertThat(framing(uploaded)).containsEntry("framing_mode", "FRAME").containsEntry("crop_x", 0.5)
                .containsEntry("crop_width", 0.5);
        assertShowsTheRightEdge(page.locator(".torg-framed-image.dcis-title-image"), 16.0 / 9);
        jdbc.update("update dcis_decision_point set image_id = null where id = ?", point);
        jdbc.update("delete from torg_image where id = ?", uploaded);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void thePageOfAFactionShowsTheRegionOfItsSymbolImage(final UiDevice device) {
        jdbc.update("update dcis_faction set symbol_image_id = ?, symbol_alt = 'SYN-UI symbol' where slug = ?", image,
                DcisUiData.FACTION_SLUG);
        Page page = open(DcisPersonas.ORGA, device, "/factions/" + DcisUiData.FACTION_SLUG);

        Locator box = page.locator(".torg-framed-image.dcis-faction-symbol");
        assertShowsTheRightEdge(box, 16.0 / 9);
        assertThat(box.locator("img")).hasAttribute("alt", "SYN-UI symbol");
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    private void capture(final Page page, final String area, final String name, final UiDevice device) {
        page.evaluate("() => window.scrollTo(0, 0)");
        screenshots().capture(page, "dcis", area, name, "orga", device);
    }

    /** A resize, for example a rotated phone, builds the selection again; the chosen frame stays. */
    private static void assertTheFrameSurvivesAResize(final Page page) {
        page.evaluate("() => { document.querySelector('#f-image-stage cropper-selection').dataset.old = 'true';"
                + " window.dispatchEvent(new Event('resize')); }");
        page.waitForFunction("() => { const s = document.querySelector('#f-image-stage cropper-selection');"
                + " return s && !s.dataset.old && s.width > 0; }");
        assertThat(page.locator("#f-image-crop-x")).hasValue("50");
        assertThat(page.locator("#f-image-crop-width")).hasValue("50");
        assertThat(page.locator("#f-image-crop-height")).hasValue("37.5");
    }

    /** The observer types at the moment when the frame appears, before the script fills in the default frame. */
    @Test
    void aValueTypedWhileTheFrameIsBuiltStays() {
        Page page = open(DcisPersonas.ORGA, UiDevice.DESKTOP, "/history/new");
        page.locator("#f-image-file").setInputFiles(new FilePayload("symbol.png", "image/png", PNG));
        page.evaluate("() => { const stage = document.querySelector('#f-image-stage');"
                + " new MutationObserver((changes, observer) => {"
                + " if (!stage.querySelector('cropper-canvas')) { return; } observer.disconnect();"
                + " const input = document.querySelector('#f-image-crop-x'); input.value = '50';"
                + " input.dispatchEvent(new Event('input', {bubbles: true})); }).observe(stage, {childList: true}); }");
        page.locator("#f-image-mode-focal").focus();
        page.keyboard().press("ArrowRight");

        assertThat(page.locator("#f-image-crop-width")).hasValue("50");
        assertThat(page.locator("#f-image-crop-x")).hasValue("50");
        assertThat(page.locator("#f-image-crop-y")).hasValue("10");
        assertThat(page.locator("#f-image-crop-height")).hasValue("80");
    }

    @Test
    void theFormOfADecisionPointFitsAWidthOf320Pixels() {
        UUID point = points.insert("SYN-UI framed point", SEED_FROM, SEED_TO, false, DcisUiData.FACTION_SLUG);
        jdbc.update("update dcis_decision_point set image_id = ? where id = ?", image, point);
        Page page = open(DcisPersonas.ORGA, UiDevice.DESKTOP, "/history/" + point + "/edit");
        page.setViewportSize(320, 640);

        assertThat(page.locator("#f-image-stage [data-framing-marker]")).isVisible();
        LayoutRules.assertInsideViewport(page.locator("#f-image-focal-x"));
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    private Map<String, Object> framing(final UUID id) {
        return jdbc.queryForMap("select framing_mode, focal_x, focal_y, crop_x, crop_width from torg_image"
                + " where id = ?", id);
    }
}
