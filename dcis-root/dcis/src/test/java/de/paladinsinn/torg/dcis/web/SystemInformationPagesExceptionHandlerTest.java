/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.dcis.web.model.Notice;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SystemInformationPagesExceptionHandlerTest {
    private final SystemInformationPagesExceptionHandler handler = new SystemInformationPagesExceptionHandler();

    @Test
    void anUnknownMessageLeadsBackWithTheNotificationNotFound() {
        var request = new MockHttpServletRequest("GET", "/admin/system-information/x");
        var response = new MockHttpServletResponse();

        assertThat(handler.notFound(new SystemInformationNotFoundException(UUID.randomUUID()), request, response))
                .isNull();

        assertThat(response.getStatus()).isEqualTo(303);
        assertThat(response.getHeader("Location")).isEqualTo(Notice.NOT_FOUND.path());
    }
}
