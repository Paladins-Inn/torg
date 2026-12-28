/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.message.UserToasts;
import org.hamcrest.Matcher;
import org.springframework.test.web.servlet.ResultMatcher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The expectations of the web tests for the toasts of a signed-in user (ADR-024): the redirect has a plain address, and
 * the toast waits in the session for the target of the redirect.
 */
final class Toasts {
    private static final String WAITING = UserToasts.class.getName() + ".waiting";

    private Toasts() {
    }

    /**
     * @param target the address of the redirect.
     * @param code   the code of the toast that the target shows.
     * @return the redirect after an action or with a notification.
     */
    static ResultMatcher redirect(final String target, final String code) {
        return redirect(equalTo(target), code);
    }

    /**
     * @param target the address of the redirect.
     * @param code   the code of the toast that the target shows.
     * @return the redirect after an action or with a notification.
     */
    static ResultMatcher redirect(final Matcher<String> target, final String code) {
        return result -> {
            status().isSeeOther().match(result);
            String location = result.getResponse().getRedirectedUrl();
            assertThat(location, target);
            assertThat(result.getRequest().getSession(false)).as("session").isNotNull();
            assertThat(String.valueOf(result.getRequest().getSession(false).getAttribute(WAITING)))
                    .contains("code=" + code + ",", "target=" + location.replaceFirst("\\?.*", "") + ",");
        };
    }
}
