/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import de.paladinsinn.torg.codex.api.observability.UserRequestClassification.RequestTier;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/** The shared scripts of {@code torg-i18n} below {@code /torg/js/} are static assets and get no request log. */
class UserRequestClassificationTimeZoneScriptTest {
    @Test
    void timeZoneScriptIsExcluded() {
        var classification = UserRequestClassification.classify(
                new MockHttpServletRequest("GET", "/torg/js/time-zone.js"));

        assertThat(classification.tier()).isEqualTo(RequestTier.EXCLUDED);
        assertThat(classification.startRoute()).isEqualTo("excluded");
    }
}
