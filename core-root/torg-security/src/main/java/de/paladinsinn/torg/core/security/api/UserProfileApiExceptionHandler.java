/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import de.paladinsinn.torg.core.security.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryEntryNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.domain.Violation;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.stream.Collectors;

/**
 * The errors of the REST API of the user profiles as RFC 9457 problem details (ADR-006, ADR-064): 401 without a
 * signed-in caller, 403 for a denied change, 404 for a missing or hidden profile, 409 for a concurrent change, 422 with
 * the violations, and 503 if the identity provider fails. The messages of the violations follow the language of the
 * request; the codes are language neutral. No message names a profile.
 */
@RestControllerAdvice(assignableTypes = {UserProfileApiController.class,
        UserProfileHistoryChangesApiController.class})
public class UserProfileApiExceptionHandler {
    /** The bundle of the texts, shared with the profile pages. */
    static final String BUNDLE = "i18n/torg-user-profile";

    /**
     * @param exception the missing login.
     * @return 401.
     */
    @ExceptionHandler(UserProfileApiController.UnauthenticatedException.class)
    public ResponseEntity<ProblemDetail> unauthenticated(final RuntimeException exception) {
        return problem(HttpStatus.UNAUTHORIZED, "Unauthorized", "The request needs a signed-in user.", List.of());
    }

    /**
     * @param exception the denied change.
     * @return 403.
     */
    @ExceptionHandler(ProfileAccessDeniedException.class)
    public ResponseEntity<ProblemDetail> forbidden(final ProfileAccessDeniedException exception) {
        return problem(HttpStatus.FORBIDDEN, "Forbidden", "The caller may not make this request.", List.of());
    }

    /**
     * @param exception the missing or hidden profile.
     * @return 404.
     */
    @ExceptionHandler(ProfileNotFoundException.class)
    public ResponseEntity<ProblemDetail> notFound(final ProfileNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Not Found", "The user profile does not exist.", List.of());
    }

    /**
     * @param exception the history entry without changes that the caller may read.
     * @return 404.
     */
    @ExceptionHandler(ProfileHistoryEntryNotFoundException.class)
    public ResponseEntity<ProblemDetail> entryNotFound(final ProfileHistoryEntryNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Not Found",
                "The history entry does not exist, or its changes are not recorded.", List.of());
    }

    /**
     * @param exception the concurrent change.
     * @return 409.
     */
    @ExceptionHandler(ConcurrentChangeException.class)
    public ResponseEntity<ProblemDetail> conflict(final ConcurrentChangeException exception) {
        return problem(HttpStatus.CONFLICT, "Conflict",
                "The user profile changed meanwhile. Read it again and repeat the change.", List.of());
    }

    /**
     * @param exception the violations.
     * @return 422.
     */
    @ExceptionHandler(InvalidProfileException.class)
    public ResponseEntity<ProblemDetail> invalid(final InvalidProfileException exception) {
        Locale locale = LocaleContextHolder.getLocale();
        ResourceBundle bundle = ResourceBundle.getBundle(BUNDLE, locale,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
        List<Map<String, String>> violations = exception.getViolations().stream()
                .map(violation -> Map.of("field", violation.field(), "code", violation.code(),
                        "message", message(bundle, locale, violation)))
                .toList();
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "Unprocessable Content",
                "The data violates the rules of the user profile.", violations);
    }

    /**
     * @param exception the failure of the identity provider.
     * @return 503.
     */
    @ExceptionHandler(IdentityProviderUnavailableException.class)
    public ResponseEntity<ProblemDetail> unavailable(final IdentityProviderUnavailableException exception) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable",
                "The identity provider could not read or change the roles. Nothing has changed.", List.of());
    }

    private static String message(final ResourceBundle bundle, final Locale locale, final Violation violation) {
        List<Object> args = new ArrayList<>();
        args.add(lookup(bundle, "user-profile.field." + violation.field(), violation.field()));
        violation.args().forEach(arg -> args.add(arg instanceof Collection<?> values
                ? values.stream().map(String::valueOf).collect(Collectors.joining(", "))
                : arg instanceof Number ? arg : String.valueOf(arg)));
        String pattern = lookup(bundle, violation.code(), violation.code());
        return new MessageFormat(pattern, locale).format(args.toArray());
    }

    private static String lookup(final ResourceBundle bundle, final String key, final String fallback) {
        try {
            return bundle.getString(key);
        } catch (MissingResourceException e) {
            return fallback;
        }
    }

    private static ResponseEntity<ProblemDetail> problem(final HttpStatus status, final String title,
                                                         final String detail, final List<?> violations) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        if (!violations.isEmpty()) {
            problem.setProperty("violations", violations);
        }
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }
}
