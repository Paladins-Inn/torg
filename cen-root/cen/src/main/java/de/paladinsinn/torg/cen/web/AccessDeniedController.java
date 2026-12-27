/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.security.CenSecurityConfig;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.Locale;
import java.util.Map;

/**
 * Shows the answer to a request that the security filter chain refused with the status 403 in the frame of the site
 * (ADR-065), for example the editor area for a user without a role. The filter chain forwards the request here before a
 * page looks for its object, so the answer is the same for an existing and for a missing object. The path of this page
 * itself is public to nobody.
 */
@Controller
@RequiredArgsConstructor
public class AccessDeniedController {
    /** The template of the page. */
    static final String VIEW = "cen/pages/accessDenied";
    private static final String HOME = "/";

    private final CenFrames frames;

    /**
     * @param locale  the language of the user.
     * @param request the forwarded request of any method; its response has the status 403 already.
     * @param model   the model.
     * @return the template of the page.
     */
    @RequestMapping(CenSecurityConfig.ACCESS_DENIED)
    public String accessDenied(final Locale locale, final HttpServletRequest request, final Model model) {
        String faction = frames.knownOrNull(request.getParameter(CenFrames.FACTION));
        CenFrame frame = frames.frame(request, locale, null, faction, refusedPage(request),
                faction == null ? Map.of() : Map.of(CenFrames.FACTION, faction));
        AccountMenu account = frame.account();
        model.addAttribute("page", new AccessDeniedPage(frame.withTitle(frame.t().text("access-denied.title")),
                account == null || account.profile() == null ? null : account.profile().href()));
        return VIEW;
    }

    /** The page behind the links of the language bar: the refused page, or the main page after a refused form. */
    private static String refusedPage(final HttpServletRequest request) {
        return "GET".equals(request.getMethod())
                && request.getAttribute(RequestDispatcher.FORWARD_REQUEST_URI) instanceof String uri
                ? uri.substring(request.getContextPath().length()) : HOME;
    }
}
