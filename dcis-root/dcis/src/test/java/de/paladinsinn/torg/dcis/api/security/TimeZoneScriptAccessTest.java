/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.web.PageRequests;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The time zone script of {@code torg-i18n} (ADR-044) is a public static resource and no page, so a login never returns
 * to it.
 */
class TimeZoneScriptAccessTest {
    @Test
    void theTimeZoneScriptIsPublicAndNoPage() {
        assertThat(DcisSecurityConfig.PUBLIC_RESOURCES).contains("/torg/js/**");
        assertThat(PageRequests.isPagePath("/torg/js/time-zone.js")).isFalse();
    }
}
