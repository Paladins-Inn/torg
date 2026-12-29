/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.json.JsonWriter;
import org.springframework.core.Ordered;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Translates editorial outcomes into machine-readable problem responses of the admin API. Responses never echo
 * protected source, submitted drafts or credentials, and missing or out-of-scope records look identical.
 *
 * <p>{@link #status(EditorialCatalogException.Reason)} is the single outcome-to-HTTP mapping of both admin surfaces.
 * As a {@link HandlerExceptionResolver} it also answers framework failures below {@code /api/admin} that never reach
 * the controller (unknown paths, methods and media types) with the same no-store vendor problem instead of an error
 * page; requests outside the admin API are left untouched.
 */
@RestControllerAdvice(assignableTypes = {EditorialCatalogApiController.class,
        EditorialDeletionApiController.class, EditorialHistoryApiController.class})
@RequiredArgsConstructor
public class EditorialApiErrors implements HandlerExceptionResolver, Ordered {
    private static final String ADMIN_API = "/api/admin/";
    private final EditorialApiMapper mapper;

    /** An update without the required {@code If-Match} precondition. */
    static class MissingRevisionException extends RuntimeException {
        MissingRevisionException() {
            super("Missing If-Match", null, false, false);
        }
    }

    /**
     * HTTP status of an editorial outcome, shared by the admin API and the admin browser.
     * @param reason the outcome category
     * @return the status
     */
    public static HttpStatus status(EditorialCatalogException.Reason reason) {
        return switch (reason) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case DENIED -> HttpStatus.FORBIDDEN;
            case STALE -> HttpStatus.PRECONDITION_FAILED;
            case INVALID -> HttpStatus.UNPROCESSABLE_CONTENT;
            case CONFLICT -> HttpStatus.CONFLICT;
            case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
        };
    }

    @ExceptionHandler(EditorialCatalogException.class)
    ResponseEntity<EditorialApiDtos.Problem> editorial(EditorialCatalogException failure) {
        return problem(status(failure.reason()), failure.reason().name().toLowerCase(Locale.ROOT).replace('_', '-'),
                failure.getMessage(), mapper.toIssueDtos(failure.issues()));
    }

    @ExceptionHandler(MissingRevisionException.class)
    ResponseEntity<EditorialApiDtos.Problem> missingRevision() {
        return problem(HttpStatus.PRECONDITION_REQUIRED, "precondition-required",
                "Send the record's current ETag in If-Match.", List.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<EditorialApiDtos.Problem> mismatch(MethodArgumentTypeMismatchException failure) {
        if ("id".equals(failure.getName())) {
            return editorial(EditorialCatalogException.notFound());
        }
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "invalid", "A request parameter is invalid.",
                List.of(new EditorialApiDtos.Issue(failure.getName(), "type", "The value has the wrong format.")));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class})
    ResponseEntity<EditorialApiDtos.Problem> unreadable() {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "invalid", "The request body is not a valid change.", List.of());
    }

    static ResponseEntity<EditorialApiDtos.Problem> problem(HttpStatus status, String code, String message,
                                                            List<EditorialApiDtos.Issue> issues) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore().cachePrivate())
                .contentType(MediaType.parseMediaType(EditorialCatalogApiController.MEDIA_TYPE))
                .body(new EditorialApiDtos.Problem(code, message, issues));
    }

    @Override
    public ModelAndView resolveException(HttpServletRequest request, HttpServletResponse response, Object handler,
                                         Exception failure) {
        if (!request.getRequestURI().startsWith(request.getContextPath() + ADMIN_API) || response.isCommitted()) {
            return null;
        }
        try {
            switch (failure) {
                case HttpMediaTypeNotAcceptableException ignored -> write(response, HttpStatus.NOT_ACCEPTABLE,
                        "not-acceptable", "Accept " + EditorialCatalogApiController.MEDIA_TYPE + ".");
                case HttpMediaTypeNotSupportedException ignored -> write(response, HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                        "unsupported-media-type", "Send " + EditorialCatalogApiController.MEDIA_TYPE + ".");
                case HttpRequestMethodNotSupportedException method -> {
                    if (method.getSupportedHttpMethods() != null) {
                        response.setHeader(HttpHeaders.ALLOW, String.join(", ",
                                method.getSupportedHttpMethods().stream().map(Object::toString).toList()));
                    }
                    write(response, HttpStatus.METHOD_NOT_ALLOWED, "method-not-allowed",
                            "The operation does not support this method.");
                }
                case NoResourceFoundException ignored -> notFound(response);
                case NoHandlerFoundException ignored -> notFound(response);
                default -> {
                    return null;
                }
            }
        } catch (IOException unwritable) {
            return null;
        }
        return new ModelAndView();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }

    private static void notFound(HttpServletResponse response) throws IOException {
        var missing = EditorialCatalogException.notFound();
        write(response, status(missing.reason()), "not-found", missing.getMessage());
    }

    private static void write(HttpServletResponse response, HttpStatus status, String code, String message)
            throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", code);
        body.put("message", message);
        body.put("issues", List.of());
        response.setStatus(status.value());
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().cachePrivate().getHeaderValue());
        response.setContentType(EditorialCatalogApiController.MEDIA_TYPE);
        response.getWriter().write(JsonWriter.standard().writeToString(body));
    }
}
