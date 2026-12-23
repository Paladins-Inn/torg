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
        return redirect("/?notice=not-found");
    }

    private static ResultMatcher redirect(final String target) {
        return result -> {
            status().isSeeOther().match(result);
            redirectedUrl(target).match(result);
        };
    }
}
