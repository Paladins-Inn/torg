/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** An account that cannot be closed without its legal history entries answers 503 in the shared REST API (ADR-053). */
class SharedProfileLegalEntryAdviceTest {
    @Test
    void theAnswerIsAProblemThatNamesNoObject() {
        UUID operative = UUID.randomUUID();
        var answer = new SharedProfileLegalEntryAdvice(TestLocalizer.create().forLocale(java.util.Locale.UK)).legalEntryNotWritten(
                new LegalEntryNotWrittenException(HistoryOwnerType.OPERATIVE, operative,
                        new IllegalStateException("syn")));
        assertThat(answer.getStatusCode().value()).isEqualTo(503);
        assertThat(answer.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(answer.getBody().getTitle()).isEqualTo("Change not made");
        assertThat(answer.getBody().toString()).doesNotContain(operative.toString());
    }
}
