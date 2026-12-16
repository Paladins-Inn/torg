/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.web.csrf.CsrfToken;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CsrfViewModel#fromRequest} resolves the anti-forgery token of the request and returns {@code null}
 * when there is no request or no usable token (ADR-023).
 */
class CsrfViewModelTest {

    @Test
    void missingRequestHasNoToken() {
        assertThat(CsrfViewModel.fromRequest(null)).isNull();
    }

    @Test
    void tokenWithoutValueIsNotRendered() {
        MockHttpServletRequest withoutValue = new MockHttpServletRequest();
        withoutValue.setAttribute(CsrfToken.class.getName(), token(null));
        MockHttpServletRequest blankValue = new MockHttpServletRequest();
        blankValue.setAttribute("_csrf", token("  "));

        assertThat(CsrfViewModel.fromRequest(withoutValue)).isNull();
        assertThat(CsrfViewModel.fromRequest(blankValue)).isNull();
    }

    @Test
    void tokenUnderTheShortAttributeNameIsResolved() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("_csrf", token("masked-token"));

        assertThat(CsrfViewModel.fromRequest(request))
                .isEqualTo(new CsrfViewModel("_csrf", "X-CSRF-TOKEN", "masked-token"));
    }

    private static CsrfToken token(final String value) {
        return new CsrfToken() {
            @Override
            public String getHeaderName() {
                return "X-CSRF-TOKEN";
            }

            @Override
            public String getParameterName() {
                return "_csrf";
            }

            @Override
            public String getToken() {
                return value;
            }
        };
    }
}
