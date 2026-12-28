/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The login link of the sidebar of the DCIS (ADR-043, ADR-064): it names the current page with its kept query, except
 * on a page whose notification offers the login for a saved request, and except for a current page that is no page of
 * the UI.
 */
class FrameLoginReturnTest {
    private static final String LOGIN = "/ctx/oauth2/authorization/sso";

    private static Frame frame(final String currentUrl, final List<Option> kept, final Notice notice) {
        return new Frame(null, "/ctx", "invented-order", null, List.of(), List.of(), false, false, null, null,
                currentUrl, kept, notice, false);
    }

    @Test
    void theLinkNamesTheCurrentPageWithItsKeptQuery() {
        assertThat(frame("/ctx/missions", List.of(), null).loginReturnUrl())
                .isEqualTo(LOGIN + "?returnTo=%2Fmissions");
        assertThat(frame("/ctx/operative", List.of(new Option("q", "a b", false), new Option("page", "2", false)),
                Notice.NOT_FOUND).loginReturnUrl())
                .isEqualTo(LOGIN + "?returnTo=%2Foperative%3Fq%3Da%2Bb%26page%3D2");
        assertThat(frame("/ctx/", List.of(), Notice.ARBITRATION_CONFLICT).loginReturnUrl())
                .isEqualTo(LOGIN + "?returnTo=%2F");
    }

    @Test
    void aPageWithTheNotificationOfTheLoginNamesNoPage() {
        assertThat(frame("/ctx/", List.of(), Notice.LOGIN_REQUIRED).loginReturnUrl()).isEqualTo(LOGIN);
        assertThat(frame("/ctx/", List.of(), Notice.LOGIN_FAILED).loginReturnUrl()).isEqualTo(LOGIN);
    }

    @Test
    void anUnknownOrForeignCurrentPageIsLeftOut() {
        assertThat(frame(null, List.of(), null).loginReturnUrl()).isEqualTo(LOGIN);
        assertThat(frame("/other/missions", List.of(), null).loginReturnUrl()).isEqualTo(LOGIN);
        assertThat(frame("/ctx/api/operatives", List.of(), null).loginReturnUrl()).isEqualTo(LOGIN);
        assertThat(frame("/ctx/error", List.of(), null).loginReturnUrl()).isEqualTo(LOGIN);
        assertThat(frame("/ctx//evil.example", List.of(), null).loginReturnUrl()).isEqualTo(LOGIN);
    }
}
