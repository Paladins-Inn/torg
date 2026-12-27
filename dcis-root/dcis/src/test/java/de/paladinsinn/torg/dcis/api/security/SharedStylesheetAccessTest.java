/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.web.PageRequests;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The stylesheet of the shared messages of {@code torg-content} (ADR-024) is a public static resource and no page. */
class SharedStylesheetAccessTest {
    @Test
    void theStylesheetOfTheMessagesIsPublicAndNoPage() {
        assertThat(DcisSecurityConfig.PUBLIC_RESOURCES).contains("/torg/css/**");
        assertThat(PageRequests.isPagePath("/torg/css/messages")).isFalse();
    }
}
