/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationAccessDeniedException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/**
 * Renders the error answers of the admin pages of the system information (ADR-059): a user who is no administrator is
 * led back to the last page with the notification {@code access-denied-admin}, and an unknown message leads back to
 * the last page with the notification {@code not-found}.
 */
@Slf4j
@ControllerAdvice(assignableTypes = SystemInformationPagesController.class)
public class SystemInformationPagesExceptionHandler {
    /**
     * @param exception the denied access; anonymous users never get here, the login is required first.
     * @param request   the request.
     * @param response  the response.
     * @return {@code null}: the response leads to the last page or the home page with the notification
     *         {@code access-denied-admin} ({@link NoticeRedirects#accessDeniedAdmin}).
     */
    @ExceptionHandler(SystemInformationAccessDeniedException.class)
    public String forbidden(final SystemInformationAccessDeniedException exception, final HttpServletRequest request,
                            final HttpServletResponse response) {
        log.info("System information not opened: {}", exception.getMessage());
        return NoticeRedirects.accessDeniedAdmin(request, response);
    }

    /**
     * @param exception the unknown message.
     * @param request   the request.
     * @param response  the response.
     * @return {@code null}: the response leads to the last page or the home page with the notification
     *         {@code not-found} ({@link NoticeRedirects#notFound}).
     */
    @ExceptionHandler(SystemInformationNotFoundException.class)
    public String notFound(final SystemInformationNotFoundException exception, final HttpServletRequest request,
                           final HttpServletResponse response) {
        return NoticeRedirects.notFound(request, response);
    }
}
