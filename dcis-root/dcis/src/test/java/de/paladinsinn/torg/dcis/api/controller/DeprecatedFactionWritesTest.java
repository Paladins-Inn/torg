/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** Requests that reach no operation of the faction resource carry no headers of the deprecation (ADR-008, ADR-043). */
class DeprecatedFactionWritesTest {
    @ParameterizedTest
    @ValueSource(strings = {"HEAD", "GET", "POST"})
    void onlyAnOperationIsDeprecated(final String method) {
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(new DeprecatedFactionWrites().preHandle(new MockHttpServletRequest(method, "/api/faction"), response,
                new Object())).isTrue();

        assertThat(response.getHeaderNames()).isEmpty();
    }
}
