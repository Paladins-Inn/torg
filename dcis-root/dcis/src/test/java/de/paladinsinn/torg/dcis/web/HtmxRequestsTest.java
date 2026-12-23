/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The choice between the full page and the result fragment: an htmx request gets the fragment, a history restore of
 * htmx and a request of the browser get the full page.
 */
class HtmxRequestsTest {

    @ParameterizedTest(name = "[{index}] HX-Request \"{0}\", HX-History-Restore-Request \"{1}\" → {2}")
    @CsvSource(delimiter = '|', nullValues = "null", value = {
            "true | null  | true",
            "true | false | true",
            "true | true  | false",
            "true | TRUE  | false",
            "null | null  | false",
            "null | true  | false",
    })
    void onlyAnHtmxRequestThatRestoresNoHistoryGetsTheFragment(final String htmx, final String restore,
                                                               final boolean partial) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/operative");
        if (restore != null) {
            request.addHeader(HtmxRequests.HISTORY_RESTORE, restore);
        }

        assertThat(HtmxRequests.partial(htmx, request)).isEqualTo(partial);
    }

    @Test
    void theResponseVariesByBothHeaders() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        HtmxRequests.vary(response);

        assertThat(response.getHeaders(HttpHeaders.VARY)).containsExactly("HX-Request", "HX-History-Restore-Request");
    }
}
