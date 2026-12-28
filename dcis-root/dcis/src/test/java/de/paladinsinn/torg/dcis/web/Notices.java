/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import org.springframework.test.web.servlet.ResultMatcher;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The expectations of the web tests for a page request that leads to the home page with a notification: a page that
 * needs a login, and a page that does not exist or shows an object the reader may not see.
 */
final class Notices {
    private Notices() {
    }

    /** @return the redirect of a page that needs a login. */
    static ResultMatcher loginRequired() {
        return redirect("/?notice=login-required");
    }

    /** @return the redirect of a page that does not exist. */
    static ResultMatcher notFound() {
        // The toast of a signed-in user waits in the session; a visitor gets the code in the address (ADR-024).
        return result -> {
            String location = String.valueOf(result.getResponse().getRedirectedUrl());
            (location.contains("notice=") ? redirect("/?notice=not-found") : Toasts.redirect("/", "not-found"))
                    .match(result);
        };
    }

    private static ResultMatcher redirect(final String target) {
        return result -> {
            status().isSeeOther().match(result);
            redirectedUrl(target).match(result);
        };
    }
}
