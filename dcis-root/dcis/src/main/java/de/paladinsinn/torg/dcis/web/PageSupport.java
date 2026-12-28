/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDataException;
import de.paladinsinn.torg.dcis.support.ViolationMessages;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.web.model.Notice;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.View;

import java.util.List;

/**
 * Small helpers the page controllers of the missions, briefings, and debriefs share.
 */
final class PageSupport {
    /** The control character DEL, the last of the ASCII control characters. */
    private static final int DELETE_CONTROL = 0x7f;

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private PageSupport() {
    }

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
     * @param request the request.
     * @param path    the target below the context path.
     * @param notice  the notification that the target shows as a toast, for example a conflict; never the result of an
     *                action, whose toast comes from its domain event (ADR-024).
     * @return the redirect that answers a POST with 303.
     */
    static String redirect(final HttpServletRequest request, final String path, final Notice notice) {
        return redirect(request, NoticeRedirects.announce(request, notice, path));
    }

    /**
     * Accepts the page that a form asks to return to only if it is a path of this application: it starts with the
     * context path and a slash, is no protocol-relative address ({@code //}), and has no backslash or control
     * character. Everything else, such as an address of another site, falls back.
     *
     * @param request  the request.
     * @param returnTo the requested target, may be {@code null}.
     * @param fallback the path below the context path to use if the target is missing or not a path of this
     *                 application.
     * @return the path below the context path to redirect to.
     */
    static String localPath(final HttpServletRequest request, final String returnTo, final String fallback) {
        String prefix = request.getContextPath() + "/";
        boolean local = returnTo != null && returnTo.startsWith(prefix) && !returnTo.startsWith(prefix + "/")
                && returnTo.chars().noneMatch(c -> c == '\\' || c < ' ' || c == DELETE_CONTROL);
        return local ? returnTo.substring(request.getContextPath().length()) : fallback;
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
