/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.consent;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * The consent dialog and the cookie settings of a page (ADR-067).
 *
 * @param consent    the decision of the visitor.
 * @param open       whether the page shows the dialog.
 * @param closable   whether the visitor may close the dialog without a choice.
 * @param context    the context path.
 * @param returnTo   the page to which the choice returns, with the context path.
 */
public record CookieConsentView(CookieConsent consent, boolean open, boolean closable, String context,
                                String returnTo) {
    private static final String REQUEST_ATTRIBUTE = CookieConsentView.class.getName();

    /** @return the view of the current request; {@code null} outside a request of a page. */
    public static CookieConsentView current() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                && attributes.getRequest().getAttribute(REQUEST_ATTRIBUTE) instanceof CookieConsentView view
                ? view : null;
    }

    /** @return the link to the cookie settings for the footer of the current page. */
    public static String settingsUrl() {
        var view = current();
        return view == null ? CookieConsentController.PATH : view.action() + "?" + CookieConsentController.RETURN_TO
                + "=" + URLEncoder.encode(view.returnTo(), StandardCharsets.UTF_8);
    }

    /**
     * @param request the request of the page.
     * @param consent the decision of the visitor.
     * @param exempt  whether the page stays readable without a decision.
     * @return the view.
     */
    static CookieConsentView of(final HttpServletRequest request, final CookieConsent consent, final boolean exempt) {
        boolean closable = consent.decided() || exempt;
        boolean open = !closable || request.getParameter(LocalPage.OPEN) != null;
        String home = request.getContextPath() + "/";
        // A page that answers a form or an error has no address of its own to return to.
        boolean addressable = "GET".equals(request.getMethod())
                && request.getDispatcherType() == DispatcherType.REQUEST;
        String query = request.getQueryString();
        String page = request.getRequestURI() + (query == null ? "" : "?" + query);
        return new CookieConsentView(consent, open, closable, request.getContextPath(),
                addressable ? LocalPage.of(page, home) : home);
    }

    /**
     * Makes this view the one of the request.
     *
     * @param request the request.
     */
    void applyTo(final HttpServletRequest request) {
        request.setAttribute(REQUEST_ATTRIBUTE, this);
    }

    /** @return the address that stores the choice. */
    public String action() {
        return context + CookieConsentController.PATH;
    }
}
