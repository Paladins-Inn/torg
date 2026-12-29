/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.microsoft.playwright.BrowserContext;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The prepared cookie decision of the UI tests (ADR-058, ADR-067). */
@UiTest
class UiConsentTest {
    @Test
    void allOptionalCookiesAreAllowedForTheApplicationOnly() {
        try (BrowserContext context = UiBrowser.shared().newContext(UiDevice.DESKTOP)) {
            UiConsent.allowAll(context, "http://localhost:4711/");

            assertThat(context.cookies("http://localhost:4711/page")).singleElement().satisfies(cookie -> {
                assertThat(cookie.name).isEqualTo("TORG_CONSENT");
                assertThat(cookie.value).isEqualTo("1.lang.tz");
            });
            assertThat(context.cookies("http://other.test/")).isEmpty();
        }
    }
}
