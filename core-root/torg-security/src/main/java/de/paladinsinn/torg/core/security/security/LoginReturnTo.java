/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.savedrequest.SimpleSavedRequest;
import org.springframework.web.util.UriUtils;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * The page of origin of an OpenID Connect (OIDC) login (ADR-064): the login link of a page carries the page in the
 * request parameter {@value #PARAMETER}, and after the login the browser returns to it.
 *
 * <p>The value comes from the browser and is not trusted. It counts only as a local page of the application
 * (open-redirect protection):</p>
 * <ul>
 *     <li>It starts with exactly one slash, so it has no scheme and no host, and it has no fragment.</li>
 *     <li>It has at most {@value #MAX_LENGTH} characters, only printable ASCII characters, and no backslash.</li>
 *     <li>Its decoded path starts with exactly one slash and has no backslash, no control character, no percent sign
 *         (double encoding), no semicolon, and no dot segment ({@code .}, {@code ..}), so normalising it changes
 *         nothing.</li>
 *     <li>The decoded path is a page of the application, as the predicate of the application decides; for example no
 *         REST API, no static resource, no fragment, and no endpoint of the login or the logout.</li>
 * </ul>
 * <p>The result is the path below the context path with its query, never an absolute URL.</p>
 */
public final class LoginReturnTo {
    /** The request parameter of the login link that names the page of origin. */
    public static final String PARAMETER = "returnTo";
    /**
     * The session attribute of the saved request of {@code HttpSessionRequestCache}, which
     * {@code SavedRequestAwareAuthenticationSuccessHandler} reads after the login.
     */
    public static final String SAVED_REQUEST_ATTRIBUTE = "SPRING_SECURITY_SAVED_REQUEST";
    /** The maximum length of a page of origin. */
    public static final int MAX_LENGTH = 2048;
    /** The header that HTMX sends with each of its requests (ADR-021). */
    static final String HX_REQUEST = "HX-Request";
    private static final char FIRST_PRINTABLE = '!';
    private static final char LAST_PRINTABLE = '~';
    private static final char DELETE = 0x7f;

    private final Predicate<String> pages;

    /**
     * @param pages decides whether a decoded path below the context path, without query, is a page of the
     *              application.
     */
    public LoginReturnTo(final Predicate<String> pages) {
        this.pages = Objects.requireNonNull(pages, "pages");
    }

    /**
     * @param others the paths below the context path that are no pages, and the paths below them, for example
     *               {@code /api} or {@code /logout}.
     * @return the rules for an application whose pages are all paths except the given ones and except every path whose
     *         last segment looks like a file name (it contains a dot).
     */
    public static LoginReturnTo excluding(final Collection<String> others) {
        List<String> prefixes = List.copyOf(others);
        return new LoginReturnTo(path -> prefixes.stream()
                .noneMatch(prefix -> path.equals(prefix) || path.startsWith(prefix + "/"))
                && !path.substring(path.lastIndexOf('/') + 1).contains("."));
    }

    /**
     * @param candidate the page of origin as the browser sent it; may be {@code null}.
     * @return the page of origin below the context path with its query; empty if it does not count.
     */
    public Optional<String> validate(final String candidate) {
        if (candidate == null || candidate.length() > MAX_LENGTH || !printableAscii(candidate)
                || candidate.indexOf('\\') >= 0 || !singleSlash(candidate)) {
            return Optional.empty();
        }
        URI uri;
        try {
            uri = new URI(candidate);
        } catch (URISyntaxException invalid) {
            return Optional.empty();
        }
        if (uri.getRawFragment() != null) {
            return Optional.empty();
        }
        String path = UriUtils.decode(uri.getRawPath(), StandardCharsets.UTF_8);
        return safePath(path) && pages.test(path) ? Optional.of(candidate) : Optional.empty();
    }

    /**
     * @param request the request of a page.
     * @return the page of the request below the context path with its query; empty if it is no GET request, an HTMX
     *         request, or no page that counts.
     */
    public Optional<String> currentPage(final HttpServletRequest request) {
        String uri = request.getRequestURI();
        String context = request.getContextPath();
        if (!"GET".equals(request.getMethod()) || request.getHeader(HX_REQUEST) != null
                || !uri.startsWith(context)) {
            return Optional.empty();
        }
        String query = request.getQueryString();
        return validate(uri.substring(context.length()) + (query == null ? "" : "?" + query));
    }

    /**
     * @param loginUrl the start of the login, for example {@code /oauth2/authorization/sso}.
     * @param request  the request of the page that shows the link.
     * @return the login link that returns to the page of the request; the plain start of the login if the page does
     *         not count.
     */
    public String loginLink(final String loginUrl, final HttpServletRequest request) {
        return link(loginUrl, currentPage(request).orElse(null));
    }

    /**
     * @param loginUrl the start of the login.
     * @param page     the page of origin below the context path; {@code null} for none.
     * @return the start of the login with the URL-encoded page of origin.
     */
    public static String link(final String loginUrl, final String page) {
        if (page == null) {
            return loginUrl;
        }
        return loginUrl + (loginUrl.indexOf('?') < 0 ? '?' : '&') + PARAMETER + "="
                + URLEncoder.encode(page, StandardCharsets.UTF_8);
    }

    /**
     * Saves the page of origin of the request parameter {@value #PARAMETER} as the saved request of the session, which
     * the success handler of the login reads. It replaces a saved request of a protected page, because the link names
     * the last page of the user. A missing or invalid parameter keeps the saved request.
     *
     * @param request the request of the start of the login.
     * @return {@code true} if the page of origin was saved.
     */
    public boolean save(final HttpServletRequest request) {
        Optional<String> page = validate(request.getParameter(PARAMETER));
        page.ifPresent(path -> request.getSession().setAttribute(SAVED_REQUEST_ATTRIBUTE,
                new SimpleSavedRequest(path)));
        return page.isPresent();
    }

    private static boolean safePath(final String path) {
        return singleSlash(path) && path.indexOf('\\') < 0 && path.indexOf('%') < 0 && path.indexOf(';') < 0
                && path.chars().noneMatch(c -> c < ' ' || c == DELETE)
                && Arrays.stream(path.split("/")).noneMatch(segment -> ".".equals(segment) || "..".equals(segment));
    }

    private static boolean singleSlash(final String value) {
        return value.startsWith("/") && !value.startsWith("//");
    }

    private static boolean printableAscii(final String value) {
        return !value.isEmpty() && value.chars().allMatch(c -> c >= FIRST_PRINTABLE && c <= LAST_PRINTABLE);
    }
}
