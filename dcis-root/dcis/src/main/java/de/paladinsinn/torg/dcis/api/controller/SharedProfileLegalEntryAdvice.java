/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.security.api.UserProfileApiController;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * The closing of an account ends the consents to the naming of its operatives (ADR-041). If a legal history entry
 * cannot be written, the account stays open (ADR-053), and the shared REST API of the user profiles of {@code
 * torg-security} answers 503 like every other API of the DCIS. If somebody changes one of the operatives at the same
 * moment, it answers 409. The advice adds no other rule to that API.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Slf4j
@RestControllerAdvice(assignableTypes = UserProfileApiController.class)
@RequiredArgsConstructor
public class SharedProfileLegalEntryAdvice {
    private final MessageLocalizer t;

    /**
     * @param exception names the data object by its id.
     * @return 503.
     */
    @ExceptionHandler(LegalEntryNotWrittenException.class)
    public ResponseEntity<ProblemDetail> legalEntryNotWritten(final LegalEntryNotWrittenException exception) {
        log.warn("API action rolled back: no legal history entry. type={}, id={}, error={}",
                exception.getOwnerType(), exception.getOwnerId(), exception.getCause().getClass().getName());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                t.text("api.problem.legal-entry-not-written.detail"));
        problem.setTitle(t.text("api.problem.legal-entry-not-written.title"));
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    /**
     * Somebody changed an operative while the closing of the account ended its consent; the account stays open.
     *
     * @param exception names the operative by its id.
     * @return 409.
     */
    @ExceptionHandler(ConcurrentChangeException.class)
    public ResponseEntity<ProblemDetail> concurrentChange(final ConcurrentChangeException exception) {
        log.info("API action rolled back: concurrent change. type={}, id={}", exception.getType(), exception.getId());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                t.text("api.problem.concurrent-change.detail"));
        problem.setTitle(t.text("api.problem.concurrent-change.title"));
        return ResponseEntity.status(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }
}
