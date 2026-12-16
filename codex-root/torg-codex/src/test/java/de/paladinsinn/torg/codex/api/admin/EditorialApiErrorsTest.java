/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Problem responses of the admin API: the shared outcome-to-status mapping, malformed parameters and bodies, and
 * framework failures below {@code /api/admin} answered with the vendor problem, never with an error page.
 */
class EditorialApiErrorsTest {
    private final EditorialApiErrors errors = new EditorialApiErrors(new EditorialApiMapperImpl());

    @Test
    void everyOutcomeHasItsStatus() {
        assertThat(EditorialApiErrors.status(EditorialCatalogException.Reason.NOT_FOUND)).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(EditorialApiErrors.status(EditorialCatalogException.Reason.DENIED)).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(EditorialApiErrors.status(EditorialCatalogException.Reason.STALE))
                .isEqualTo(HttpStatus.PRECONDITION_FAILED);
        assertThat(EditorialApiErrors.status(EditorialCatalogException.Reason.INVALID))
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(EditorialApiErrors.status(EditorialCatalogException.Reason.CONFLICT)).isEqualTo(HttpStatus.CONFLICT);
        assertThat(EditorialApiErrors.status(EditorialCatalogException.Reason.UNAVAILABLE))
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void anUnavailableAuthorizationServiceAnswersTheUnavailableProblem() {
        var response = errors.editorial(EditorialCatalogException.unavailable());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody().code()).isEqualTo("unavailable");
        assertThat(response.getHeaders().getCacheControl()).contains("no-store");
    }

    @Test
    void aMalformedRecordIdLooksLikeAMissingRecordAndOtherParametersAreInvalid() throws NoSuchMethodException {
        var parameter = new MethodParameter(EditorialCatalogApiController.class.getMethod("read", String.class,
                UUID.class), 1);

        var id = errors.mismatch(new MethodArgumentTypeMismatchException("x", UUID.class, "id", parameter, null));
        var record = errors.mismatch(new MethodArgumentTypeMismatchException("x", UUID.class, "record", parameter,
                null));

        assertThat(id.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(id.getBody()).isEqualTo(new EditorialApiDtos.Problem("not-found",
                EditorialCatalogException.notFound().getMessage(), List.of()));
        assertThat(record.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(record.getBody()).isEqualTo(new EditorialApiDtos.Problem("invalid", "A request parameter is invalid.",
                List.of(new EditorialApiDtos.Issue("record", "type", "The value has the wrong format."))));
    }

    @Test
    void anUnreadableBodyIsInvalid() {
        var response = errors.unreadable();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(response.getBody()).isEqualTo(new EditorialApiDtos.Problem("invalid",
                "The request body is not a valid change.", List.of()));
    }

    @Test
    void aCommittedResponseIsLeftUntouched() {
        var response = new MockHttpServletResponse();
        response.setCommitted(true);

        assertThat(errors.resolveException(adminRequest(), response, null,
                new NoHandlerFoundException("GET", "/api/admin/unknown", new HttpHeaders()))).isNull();
        assertThat(response.getContentAsByteArray()).isEmpty();
    }

    @Test
    void anUnknownAdminPathAnswersTheNotFoundProblem() throws Exception {
        var response = new MockHttpServletResponse();

        assertThat(errors.resolveException(adminRequest(), response, null,
                new NoHandlerFoundException("GET", "/api/admin/unknown", new HttpHeaders()))).isNotNull();

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getContentType()).isEqualTo(EditorialCatalogApiController.MEDIA_TYPE);
        assertThat(response.getContentAsString()).contains("\"code\":\"not-found\"");
    }

    @Test
    void anUnsupportedMethodWithoutKnownAlternativesSendsNoAllowHeader() throws Exception {
        var response = new MockHttpServletResponse();

        assertThat(errors.resolveException(adminRequest(), response, null,
                new HttpRequestMethodNotSupportedException("PUT"))).isNotNull();

        assertThat(response.getStatus()).isEqualTo(405);
        assertThat(response.getHeader(HttpHeaders.ALLOW)).isNull();
        assertThat(response.getContentAsString()).contains("\"code\":\"method-not-allowed\"");
    }

    @Test
    void anUnwritableResponseFallsBackToTheDefaultResolution() throws IOException {
        var response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenThrow(new IOException("closed"));

        assertThat(errors.resolveException(adminRequest(), response, null,
                new NoHandlerFoundException("GET", "/api/admin/unknown", new HttpHeaders()))).isNull();
    }

    @Test
    void requestsOutsideTheAdminApiAreLeftToTheDefaultResolution() {
        var response = new MockHttpServletResponse();

        assertThat(errors.resolveException(new MockHttpServletRequest("GET", "/admin/catalog/spells"), response, null,
                new NoHandlerFoundException("GET", "/admin/catalog/spells", new HttpHeaders()))).isNull();
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void frameworkFailuresBelowTheAdminApiAnswerTheVendorProblem() throws Exception {
        var notAcceptable = new MockHttpServletResponse();
        var unsupported = new MockHttpServletResponse();
        var noResource = new MockHttpServletResponse();
        var method = new MockHttpServletResponse();
        var other = new MockHttpServletResponse();

        errors.resolveException(adminRequest(), notAcceptable, null, new HttpMediaTypeNotAcceptableException("json"));
        errors.resolveException(adminRequest(), unsupported, null, new HttpMediaTypeNotSupportedException("xml"));
        errors.resolveException(adminRequest(), noResource, null, new NoResourceFoundException(HttpMethod.GET,
                "/api/admin/unknown", "unknown"));
        errors.resolveException(adminRequest(), method, null, new HttpRequestMethodNotSupportedException("PUT",
                List.of("GET", "PATCH")));

        assertThat(notAcceptable.getStatus()).isEqualTo(406);
        assertThat(notAcceptable.getContentAsString()).contains("\"code\":\"not-acceptable\"");
        assertThat(unsupported.getStatus()).isEqualTo(415);
        assertThat(unsupported.getContentAsString()).contains("\"code\":\"unsupported-media-type\"");
        assertThat(noResource.getStatus()).isEqualTo(404);
        assertThat(noResource.getHeader(HttpHeaders.CACHE_CONTROL)).contains("no-store");
        assertThat(method.getStatus()).isEqualTo(405);
        assertThat(method.getHeader(HttpHeaders.ALLOW)).isEqualTo("GET, PATCH");
        assertThat(errors.resolveException(adminRequest(), other, null, new IllegalStateException("bug")))
                .as("other failures keep the default handling").isNull();
        assertThat(other.getContentAsByteArray()).isEmpty();
    }

    private static MockHttpServletRequest adminRequest() {
        var request = new MockHttpServletRequest("GET", "/api/admin/unknown");
        request.setContextPath("");
        return request;
    }
}
