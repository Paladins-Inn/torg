/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDataException;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.View;

import java.util.List;

/**
 * Small helpers the page controllers of the missions, briefings, and debriefs share.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class PageSupport {
    /** The pattern of an id in a path. */
    static final String UUID_PATTERN = "[0-9a-fA-F-]{36}";

    /**
     * @param value a request parameter.
     * @return the value, {@code null} if it is blank.
     */
    static String blankToNull(final String value) {
        return value == null || value.isBlank() ? null : value;
    }

    /**
     * @param request the request.
     * @param path    the target below the context path.
     * @return the redirect that answers a POST with 303, so a reload does not post again.
     */
    static String redirect(final HttpServletRequest request, final String path) {
        request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:" + path;
    }

    /**
     * @param page the page starting at 1; smaller values are treated as 1.
     * @param size the page size.
     * @return the page request.
     */
    static PageRequest pageRequest(final int page, final int size) {
        return new PageRequest(Math.max(page, 1) - 1, size);
    }

    /**
     * @param invalid the exception of a rejected change.
     * @param t       the localizer.
     * @return the localised messages of the violations.
     */
    static List<String> messages(final InvalidDataException invalid, final MessageLocalizer t) {
        return invalid.violationCodes().stream().map(violation -> ViolationMessages.message(violation, t)).toList();
    }
}
