/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A toast with an action stays until closed (A11Y-15), and a failed HTMX request has a notification of its own that
 * the page shows in place (A11Y-19). The texts of the error summary and of the required mark exist in all bundles
 * (A11Y-16, ADR-044).
 */
class NoticeActionsAndFailuresTest {
    @Test
    void aToastWithAnActionNeverClosesItself() {
        assertThat(Notice.Severity.INFO.autoHide(false)).isTrue();
        assertThat(Notice.Severity.INFO.delayMs(false)).isEqualTo(Notice.Severity.AUTO_HIDE_DELAY_MS);
        assertThat(Notice.Severity.INFO.autoHide(true)).isFalse();
        assertThat(Notice.Severity.INFO.delayMs(true)).isZero();
        assertThat(Notice.Severity.WARNING.autoHide(false)).isFalse();
        assertThat(Notice.Severity.WARNING.delayMs(false)).isZero();
    }

    @Test
    void aFailedRequestIsAWarningThatThePageShowsInPlaceWithoutLogin() {
        assertThat(Notice.of("request-failed")).contains(Notice.REQUEST_FAILED);
        assertThat(Notice.REQUEST_FAILED.severity()).isEqualTo(Notice.Severity.WARNING);
        assertThat(Notice.REQUEST_FAILED.inPlace()).isTrue();
        assertThat(Notice.REQUEST_FAILED.offersLogin()).isFalse();
        assertThat(Notice.REQUEST_FAILED.markKey()).isEqualTo("notice.request-failed.mark");
    }

    @Test
    void theTextsExistInAllBundles() throws IOException {
        for (String bundle : List.of("messages", "messages_de", "messages_fr", "messages_es")) {
            Properties texts = new Properties();
            try (var reader = new InputStreamReader(new ClassPathResource("i18n/" + bundle + ".properties")
                    .getInputStream(), StandardCharsets.UTF_8)) {
                texts.load(reader);
            }
            for (String key : List.of(Notice.REQUEST_FAILED.key(), Notice.REQUEST_FAILED.markKey(),
                    "form.error-title", "form.required")) {
                assertThat(texts.getProperty(key)).as(bundle + ": " + key).isNotBlank();
            }
        }
    }
}
