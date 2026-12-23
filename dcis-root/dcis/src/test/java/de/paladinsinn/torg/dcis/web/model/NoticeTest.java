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
 * The fixed list of notifications of the home page: only known codes count, and every notification has its text in
 * all bundles (ADR-044).
 */
class NoticeTest {
    @Test
    void onlyTheKnownCodesNameANotification() {
        assertThat(Notice.of("login-required")).contains(Notice.LOGIN_REQUIRED);
        assertThat(Notice.of("not-found")).contains(Notice.NOT_FOUND);
        assertThat(Notice.of("<script>alert(1)</script>")).isEmpty();
        assertThat(Notice.of("NOT_FOUND")).isEmpty();
        assertThat(Notice.of(null)).isEmpty();
    }

    @Test
    void aNotificationHasItsCodeItsTextAndThePathOfTheHomePage() {
        assertThat(Notice.LOGIN_REQUIRED.code()).isEqualTo("login-required");
        assertThat(Notice.LOGIN_REQUIRED.key()).isEqualTo("notice.login-required");
        assertThat(Notice.NOT_FOUND.path()).isEqualTo("/?notice=not-found");
        assertThat(Notice.PARAMETER).isEqualTo("notice");
    }

    @Test
    void everyNotificationIsTranslatedInAllBundles() throws IOException {
        for (String bundle : List.of("messages", "messages_de", "messages_fr", "messages_es")) {
            Properties texts = new Properties();
            try (var reader = new InputStreamReader(new ClassPathResource("i18n/" + bundle + ".properties")
                    .getInputStream(), StandardCharsets.UTF_8)) {
                texts.load(reader);
            }
            for (Notice notice : Notice.values()) {
                assertThat(texts.getProperty(notice.key())).as(bundle + ": " + notice.key()).isNotBlank();
            }
            assertThat(texts.getProperty("notice.close")).as(bundle).isNotBlank();
        }
    }
}
