/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.web.model.CsrfViewModel;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.DefaultCsrfToken;

import static org.assertj.core.api.Assertions.assertThat;

class CsrfViewModelTest {
    @Test
    void theTokenOfTheRequestIsExposed() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(CsrfToken.class.getName(), new DefaultCsrfToken("X-CSRF", "_csrf", "secret"));

        assertThat(CsrfViewModel.fromRequest(request)).isEqualTo(new CsrfViewModel("_csrf", "X-CSRF", "secret"));
    }

    @Test
    void withoutTokenThereIsNoViewModel() {
        assertThat(CsrfViewModel.fromRequest(new MockHttpServletRequest())).isNull();
    }

    @Test
    void aTokenWithoutValueIsNoToken() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(CsrfToken.class.getName(), new CsrfToken() {
            @Override
            public String getHeaderName() {
                return "X-CSRF";
            }

            @Override
            public String getParameterName() {
                return "_csrf";
            }

            @Override
            public String getToken() {
                return null;
            }
        });

        assertThat(CsrfViewModel.fromRequest(request)).isNull();
    }
}
