/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.consent;

import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.TorgLocaleResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.support.RequestContextUtils;
import org.springframework.web.util.WebUtils;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The one address of the cookie settings (ADR-067): {@code GET} leads to the page of the settings, {@code POST} stores
 * the choice in the browser. It creates no session, so the application MUST exempt the {@code POST} from the CSRF
 * token, which would need one. The request changes only the cookies of the visitor, and a request of another site is
 * refused.
 */
@Controller
@RequiredArgsConstructor
public class CookieConsentController {
    /** The path below the context path; the application permits it to everyone. */
    public static final String PATH = "/torg/cookies";
    /** The settings alone, as a fragment for the settings page of the application. */
    public static final String FRAGMENT_PATH = PATH + "/settings";
    /** The parameter with the page to return to. */
    public static final String RETURN_TO = "returnTo";
    private static final Duration MAX_AGE = Duration.ofDays(365);

    private final TorgI18nProperties properties;
    private final List<CookieSettingsPage> pages;

    /**
     * @param returnTo the page of the link; without it, the referrer.
     * @param request  the request.
     * @return a redirect to the settings page of the user, else to the page of the link with the open dialog.
     */
    @GetMapping(PATH)
    public ResponseEntity<Void> settings(@RequestParam(name = RETURN_TO, required = false) final String returnTo,
                                         final HttpServletRequest request) {
        return redirect(pages.stream().map(page -> page.url(request)).flatMap(Optional::stream).findFirst()
                .orElseGet(() -> LocalPage.opened(origin(returnTo, request))));
    }

    /**
     * @param returnTo the page that shows the fragment.
     * @param request  the request.
     * @return the explanation of the cookies and the choice, in the language of the user.
     */
    @GetMapping(FRAGMENT_PATH)
    public ModelAndView fragment(@RequestParam(name = RETURN_TO, required = false) final String returnTo,
                                 final HttpServletRequest request) {
        return new ModelAndView("torg/cookies/settings", Map.of(
                "view", CookieConsentView.of(request, CookieConsent.of(request, properties), false),
                "text", CookieTexts.forLocale(LocaleContextHolder.getLocale()),
                "prefix", "torg-cookies-page",
                "returnTo", origin(returnTo, request)));
    }

    /**
     * @param choice    {@code necessary}, {@code all}, or {@code selection}.
     * @param language  the switch of the lasting language cookie, for {@code selection}.
     * @param timeZone  the switch of the time zone cookie, for {@code selection}.
     * @param returnTo  the page to return to; without it, the referrer.
     * @param fetchSite the origin of the request as the browser reports it.
     * @param request   the request.
     * @param response  the response, which gets the cookies.
     * @return a redirect to the page; 400 for an unknown choice, 403 for a request of another site.
     */
    @PostMapping(PATH)
    public ResponseEntity<Void> store(@RequestParam final String choice,
                                      @RequestParam(defaultValue = "false") final boolean language,
                                      @RequestParam(name = "time-zone", defaultValue = "false") final boolean timeZone,
                                      @RequestParam(name = RETURN_TO, required = false) final String returnTo,
                                      @RequestHeader(name = "Sec-Fetch-Site", required = false) final String fetchSite,
                                      final HttpServletRequest request, final HttpServletResponse response) {
        if ("cross-site".equals(fetchSite)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        CookieConsent consent = switch (choice) {
            case "necessary" -> CookieConsent.of(false, false);
            case "all" -> CookieConsent.of(true, true);
            case "selection" -> CookieConsent.of(language, timeZone);
            default -> CookieConsent.UNDECIDED;
        };
        if (!consent.decided()) {
            return ResponseEntity.badRequest().build();
        }
        consent.applyTo(request);
        addCookie(request, response, properties.getConsentCookieName(), consent.value(), MAX_AGE);
        if (!consent.timeZone()) {
            addCookie(request, response, properties.getTimeZoneCookieName(), "", Duration.ZERO);
        }
        if (RequestContextUtils.getLocaleResolver(request) instanceof TorgLocaleResolver resolver) {
            resolver.renew(request, response);
        }
        String page = origin(returnTo, request);
        if (!consent.language() && WebUtils.getCookie(request, properties.getCookieName()) == null) {
            // The redirect would count as a switch of the visitor, but the language came with a foreign link.
            page = LocalPage.switchedOnce(page, Stream.concat(Stream.of(properties.getParamName()),
                    properties.getAliasParamNames().stream()).toList(), properties.getPageParamName());
        }
        return redirect(page);
    }

    /**
     * The page of the choice. A page does not name itself in its links and forms, so its content does not depend on its
     * address; the browser reports the page as referrer.
     */
    private static String origin(final String returnTo, final HttpServletRequest request) {
        return LocalPage.of(returnTo != null ? returnTo : LocalPage.ofReferer(request.getHeader(HttpHeaders.REFERER)),
                request.getContextPath() + "/");
    }

    /** The scripts read both cookies, so they are not {@code HttpOnly}. */
    private static void addCookie(final HttpServletRequest request, final HttpServletResponse response,
                                  final String name, final String value, final Duration maxAge) {
        String context = request.getContextPath();
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(name, value)
                .path(context.isEmpty() ? "/" : context).maxAge(maxAge).sameSite("Lax").secure(request.isSecure())
                .build().toString());
    }

    private static ResponseEntity<Void> redirect(final String page) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).header(HttpHeaders.LOCATION, page).build();
    }
}
