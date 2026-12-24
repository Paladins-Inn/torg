/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.Frame;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Optional;
import java.util.UUID;

/**
 * Adds the button "Request arbitration" to the detail pages of debriefs and reports (ADR-060): the button challenges
 * the debrief or the report of the commander. The button is a model attribute of its own, next to the view of the
 * page, so the pages and their view models stay unchanged: {@value #URL} is the start form of the arbitration if
 * {@link ArbitrationQuery#mayStart} allows it, and missing otherwise. The advice asks the use case only for the GET
 * request of a detail page, never for the forms and fragments of the same controllers.
 */
@ControllerAdvice(assignableTypes = {DebriefPagesController.class, ReportPagesController.class})
@RequiredArgsConstructor
public class ArbitrationStartAdvice {
    /** The model attribute of the start form of the arbitration. */
    static final String URL = "arbitrationStartUrl";
    /** The path pattern of the detail page of a debrief. */
    static final String DEBRIEF_DETAIL = Frame.DEBRIEFS + "/{id:" + PageSupport.UUID_PATTERN + "}";
    /** The path pattern of the detail page of a report. */
    static final String REPORT_DETAIL = Frame.REPORTS + "/{id:" + PageSupport.UUID_PATTERN + "}";

    private final ArbitrationQuery query;
    private final OperativeCallerFactory callers;

    /**
     * @param id             the id of the shown debrief or report; {@code null} on pages without one.
     * @param authentication the user, if any.
     * @param request        the request.
     * @return the start form of an arbitration about the shown debrief or report; {@code null} if the request is no
     *         GET request of a detail page, or the user may not start such an arbitration.
     */
    @ModelAttribute(URL)
    public String arbitrationStartUrl(
            @PathVariable(name = "id", required = false) final UUID id,
            final Authentication authentication,
            final HttpServletRequest request) {
        if (id == null || !"GET".equals(request.getMethod())) {
            return null;
        }
        return subject(request, id)
                .filter(subject -> {
                    OperativeCaller caller = callers.from(authentication);
                    return !caller.isAnonymous() && query.mayStart(subject, caller);
                })
                .map(subject -> request.getContextPath() + ArbitrationPagesController.NEW + "?type="
                        + subject.type().name() + "&id=" + subject.id())
                .orElse(null);
    }

    private static Optional<ArbitrationSubject> subject(final HttpServletRequest request, final UUID id) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (DEBRIEF_DETAIL.equals(pattern)) {
            return Optional.of(ArbitrationSubject.debrief(id));
        }
        if (REPORT_DETAIL.equals(pattern)) {
            return Optional.of(ArbitrationSubject.report(id));
        }
        return Optional.empty();
    }
}
