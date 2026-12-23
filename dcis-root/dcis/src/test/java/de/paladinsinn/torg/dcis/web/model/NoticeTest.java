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
    void theSeverityDecidesHowTheToastBehaves() {
        Notice.Severity info = Notice.Severity.INFO;
        assertThat(info.cssName()).isEqualTo("info");
        assertThat(info.key()).isEqualTo("notice.severity.info");
        assertThat(info.icon()).isEqualTo("bi-info-circle-fill");
        assertThat(info.ariaRole()).isEqualTo("status");
        assertThat(info.ariaLive()).isEqualTo("polite");
        assertThat(info.autoHide()).isTrue();
        assertThat(info.delayMs()).isEqualTo(6000);

        Notice.Severity warning = Notice.Severity.WARNING;
        assertThat(warning.cssName()).isEqualTo("warning");
        assertThat(warning.key()).isEqualTo("notice.severity.warning");
        assertThat(warning.icon()).isEqualTo("bi-exclamation-triangle-fill");
        assertThat(warning.ariaRole()).isEqualTo("alert");
        assertThat(warning.ariaLive()).isEqualTo("assertive");
        assertThat(warning.autoHide()).isFalse();
        assertThat(warning.delayMs()).isZero();
    }

    @Test
    void theHintsAreInfoToastsAndOnlyTheLoginHintOffersTheLogin() {
        assertThat(Notice.LOGIN_REQUIRED.severity()).isEqualTo(Notice.Severity.INFO);
        assertThat(Notice.NOT_FOUND.severity()).isEqualTo(Notice.Severity.INFO);
        assertThat(Notice.LOGIN_REQUIRED.offersLogin()).isTrue();
        assertThat(Notice.NOT_FOUND.offersLogin()).isFalse();
    }

    @Test
    void aFailedLoginIsAWarningThatOffersTheLoginAgain() {
        assertThat(Notice.of("login-failed")).contains(Notice.LOGIN_FAILED);
        assertThat(Notice.LOGIN_FAILED.key()).isEqualTo("notice.login-failed");
        assertThat(Notice.LOGIN_FAILED.path()).isEqualTo("/?notice=login-failed");
        assertThat(Notice.LOGIN_FAILED.severity()).isEqualTo(Notice.Severity.WARNING);
        assertThat(Notice.LOGIN_FAILED.offersLogin()).isTrue();
    }

    @Test
    void everySeverityIsTranslatedInAllBundles() throws IOException {
        for (String bundle : List.of("messages", "messages_de", "messages_fr", "messages_es")) {
            Properties texts = new Properties();
            try (var reader = new InputStreamReader(new ClassPathResource("i18n/" + bundle + ".properties")
                    .getInputStream(), StandardCharsets.UTF_8)) {
                texts.load(reader);
            }
            for (Notice.Severity severity : Notice.Severity.values()) {
                assertThat(texts.getProperty(severity.key())).as(bundle + ": " + severity.key()).isNotBlank();
            }
        }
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
