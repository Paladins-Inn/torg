/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.FactionInUseException;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionSlugTakenException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidFactionException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.Map;

/**
 * Reports the errors of the DCIS API as RFC 9457 problem details ({@code application/problem+json}, ADR-006). Titles,
 * details and violation messages are translated into the language of the request; the codes are stable.
 */
@Slf4j
@RestControllerAdvice(assignableTypes = {OperativeApiController.class, OperativeHistoryApiController.class,
        OperativePersonnelFileApiController.class, CatalogReferenceApiController.class, FactionApiController.class})
@RequiredArgsConstructor
public class ApiExceptionHandler {
    private final MessageLocalizer t;

    /**
     * @param exception the violated policies.
     * @return 422 with the localized violations.
     */
    @ExceptionHandler(InvalidOperativeException.class)
    public ResponseEntity<ProblemDetail> invalid(final InvalidOperativeException exception) {
        return respond(withViolations(problem(HttpStatus.UNPROCESSABLE_CONTENT, "invalid"),
                exception.violationCodes()));
    }

    /**
     * The rules of a faction, the slug among them, are checked like the syntax of the request (ADR-043).
     *
     * @param exception the violated rules of a faction.
     * @return 400 with the localized violations.
     */
    @ExceptionHandler(InvalidFactionException.class)
    public ResponseEntity<ProblemDetail> invalidFaction(final InvalidFactionException exception) {
        log.debug("API faction invalid. reason={}", exception.getMessage());
        return respond(withViolations(problem(HttpStatus.BAD_REQUEST, "invalid-faction"),
                exception.violationCodes()));
    }

    /**
     * @param exception the slug of another faction, deleted ones included.
     * @return 409.
     */
    @ExceptionHandler(FactionSlugTakenException.class)
    public ResponseEntity<ProblemDetail> slugTaken(final FactionSlugTakenException exception) {
        log.info("API faction slug taken. slug={}", exception.getSlug());
        return respond(problem(HttpStatus.CONFLICT, "faction-slug-taken"));
    }

    /**
     * @param exception the faction with active operatives.
     * @return 409.
     */
    @ExceptionHandler(FactionInUseException.class)
    public ResponseEntity<ProblemDetail> factionInUse(final FactionInUseException exception) {
        log.info("API faction in use. slug={}, operatives={}", exception.getSlug(), exception.getOperatives());
        return respond(problem(HttpStatus.CONFLICT, "faction-in-use"));
    }

    /**
     * @param exception the denied access.
     * @return 403.
     */
    @ExceptionHandler(OperativeAccessDeniedException.class)
    public ResponseEntity<ProblemDetail> forbidden(final OperativeAccessDeniedException exception) {
        log.info("API access denied. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.FORBIDDEN, "forbidden"));
    }

    /**
     * @param exception the unknown operative or faction; a deleted faction looks the same.
     * @return 404.
     */
    @ExceptionHandler({OperativeNotFoundException.class, UnknownFactionException.class,
            FactionNotFoundException.class})
    public ResponseEntity<ProblemDetail> notFound(final RuntimeException exception) {
        log.debug("API resource not found. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.NOT_FOUND, "not-found"));
    }

    /**
     * @param exception malformed input: unreadable body, wrong parameter type or illegal paging.
     * @return 400.
     */
    @ExceptionHandler({IllegalArgumentException.class, TypeMismatchException.class,
            HttpMessageNotReadableException.class})
    public ResponseEntity<ProblemDetail> badRequest(final Exception exception) {
        log.debug("API request malformed. reason={}", exception.getMessage());
        return respond(problem(HttpStatus.BAD_REQUEST, "bad-request"));
    }

    private ProblemDetail withViolations(final ProblemDetail problem, final List<Violation> codes) {
        List<Map<String, Object>> violations = codes.stream()
                .<Map<String, Object>>map(violation -> Map.of(
                        "field", violation.field(),
                        "code", violation.code(),
                        "message", ViolationMessages.message(violation, t)))
                .toList();
        problem.setProperty("violations", violations);
        return problem;
    }

    private ProblemDetail problem(final HttpStatus status, final String kind) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, t.text("api.problem." + kind + ".detail"));
        problem.setTitle(t.text("api.problem." + kind + ".title"));
        return problem;
    }

    private static ResponseEntity<ProblemDetail> respond(final ProblemDetail problem) {
        return ResponseEntity.status(problem.getStatus()).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }
}
