/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/**
 * Reader-UI-scoped exception handler rendering safe HTML error screens and logging unexpected
 * technical failures at {@code ERROR} per ADR-022 without affecting {@code /api/*} REST controllers.
 */
@ControllerAdvice(basePackages = "de.paladinsinn.torg.codex.web.codex")
@RequiredArgsConstructor
@Slf4j
public class CodexExceptionAdvice {

    private final CodexViewMapper viewMapper;

    @ExceptionHandler(Exception.class)
    public String handleUnexpectedException(
            final Exception exception,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Authentication authentication,
            final Model model) {
        log.atError()
                .addKeyValue("requestPath", request.getRequestURI())
                .addKeyValue("exceptionClass", exception.getClass().getName())
                .setCause(exception)
                .log("Unhandled technical failure in reader UI controller");
        response.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-store");
        model.addAttribute("model", viewMapper.toNotFoundViewModel(
                null,
                "Unexpected Error",
                "An unexpected error occurred while rendering this page.",
                authentication));
        return "codex/pages/notFound";
    }
}
