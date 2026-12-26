/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * An unknown user profile of the activity endpoints of the DCIS answers 404 (ADR-056); the profiles themselves are
 * answered by the shared REST contract of torg-security (ADR-064).
 */
class ApiExceptionHandlerUserProfileTest {
    @Test
    void anUnknownProfileAnswers404() {
        ResponseEntity<ProblemDetail> answer = new ApiExceptionHandler(TestLocalizer.create())
                .userProfileNotFound(new UserProfileNotFoundException(UUID.randomUUID()));

        assertThat(answer.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
