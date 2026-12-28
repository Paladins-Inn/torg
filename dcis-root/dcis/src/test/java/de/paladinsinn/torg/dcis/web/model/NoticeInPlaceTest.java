/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.application.message.UserToastRequested;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The notifications that an HTMX request shows in place (ADR-024): only {@code not-found}, with the event of the
 * header {@code HX-Trigger} and the text of the error mark in every bundle.
 */
class NoticeInPlaceTest {
    @Test
    void onlyAMissingObjectIsShownInPlace() {
        // A11Y-19: a failed request is shown in place too (change approved with the order of 2026-12-27).
        assertThat(Arrays.stream(Notice.values()).filter(Notice::inPlace)).containsExactly(Notice.NOT_FOUND,
                Notice.REQUEST_FAILED);
    }

    @Test
    void theEventCarriesTheSeverityAndTheCode() {
        assertThat(Notice.NOT_FOUND.event())
                .isEqualTo(UserToastRequested.of(UserToastRequested.Severity.INFO, "not-found"));
        assertThat(Notice.LOGIN_FAILED.event())
                .isEqualTo(UserToastRequested.of(UserToastRequested.Severity.WARNING, "login-failed"));
    }

    @Test
    void theErrorMarkHasItsTextInEveryBundle() throws IOException {
        assertThat(Notice.NOT_FOUND.markKey()).isEqualTo("notice.not-found.mark");
        for (String bundle : new String[] {"", "_de", "_es", "_fr"}) {
            Properties texts = new Properties();
            try (InputStream in = getClass().getResourceAsStream("/i18n/messages" + bundle + ".properties")) {
                texts.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
            assertThat(texts.getProperty(Notice.NOT_FOUND.markKey())).as(bundle).isNotBlank();
            assertThat(texts.getProperty("briefing.list.found")).as(bundle).contains("{0}");
            assertThat(texts).as(bundle).doesNotContainKey("nav.userProfiles.list");
        }
    }
}
