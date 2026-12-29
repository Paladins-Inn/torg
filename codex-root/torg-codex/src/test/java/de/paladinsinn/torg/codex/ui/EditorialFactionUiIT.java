/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.ui;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.FilePayload;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The life of a faction with Playwright (ADR-025, ADR-042, ADR-043, ADR-058): an editor of the core rulebook creates it
 * with the default publication, uploads its logo, sees it as a reader does, and deletes it after the confirmation. The
 * upload is a real multipart request with the CSRF token of the form.
 */
class EditorialFactionUiIT extends CodexUiTestSupport {
    private static final Persona EDITOR = CodexPersonas.editor("factions-ui", "core-rulebook");
    private static final String NAME = "SYN-UI faction";

    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM torg_editorial_audit WHERE target_category = 'faction'");
        jdbc.update("DELETE FROM torg_faction WHERE name = ?", NAME);
    }

    private static byte[] png() throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB), "png", bytes);
        return bytes.toByteArray();
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void anEditorCreatesIllustratesAndDeletesAFaction(final UiDevice device) throws Exception {
        String slug = "syn-ui-" + device.name().toLowerCase(java.util.Locale.ROOT);
        Page page = open(EDITOR, device, "/admin/catalog/factions/new");
        page.waitForFunction("() => document.readyState === 'complete' && window.htmx"
                + " && document.getElementById('field-publications').tomselect"
                + " && document.getElementById('field-text').editorialEditor");
        assertThat(page.evaluate("() => document.getElementById('field-publications').value")).isEqualTo("core-rulebook");
        page.fill("#field-name", NAME);
        page.fill("#field-slug", slug);
        page.click("#editorial-save");
        page.waitForSelector("#editorial-images");
        LayoutRules.assertVisible(page.locator("#editorial-delete"));

        page.click("#editorial-images");
        page.waitForSelector("#editorial-images-save");
        page.setInputFiles("#image-logo-file", new FilePayload("logo.png", "image/png", png()));
        page.click("#editorial-images-save");
        page.waitForSelector("#field-logo img");
        assertThat(page.evaluate("() => document.querySelector('#field-logo img').alt")).isEqualTo("Logo of " + NAME);

        page.navigate(url("/factions/" + slug));
        LayoutRules.assertVisible(page.locator("img[alt='Logo of " + NAME + "']"));
        LayoutRules.assertNoHorizontalOverflow(page);

        page.goBack();
        page.click("#editorial-delete");
        page.waitForSelector("#editorial-delete-confirm");
        LayoutRules.assertNoHorizontalOverflow(page);
        page.click("#editorial-delete-confirm");
        page.waitForSelector("#editorial-results");
        page.waitForSelector("[data-torg-toast-code='editorial-entry-deleted']");
        assertThat(page.locator("#editorial-results").textContent()).doesNotContain(NAME);
        assertThat(page.navigate(url("/factions/" + slug)).status()).isEqualTo(404);
    }
}
