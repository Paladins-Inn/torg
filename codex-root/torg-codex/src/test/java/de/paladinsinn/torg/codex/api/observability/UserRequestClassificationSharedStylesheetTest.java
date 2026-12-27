/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import de.paladinsinn.torg.codex.api.observability.UserRequestClassification.RequestTier;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/** The shared stylesheets of {@code torg-content} below {@code /torg/css/} are static assets without request log. */
class UserRequestClassificationSharedStylesheetTest {
    @Test
    void theStylesheetOfTheMessagesIsExcluded() {
        assertThat(UserRequestClassification.classify(new MockHttpServletRequest("GET", "/torg/css/messages.css"))
                .tier()).isEqualTo(RequestTier.EXCLUDED);
    }
}
