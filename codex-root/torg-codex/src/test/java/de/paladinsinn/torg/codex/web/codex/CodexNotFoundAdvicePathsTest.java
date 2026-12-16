/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import de.paladinsinn.torg.codex.web.codex.model.NotFoundViewModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests of the reader's not-found page for unknown paths (ADR-040): the bare {@code /api} and {@code /admin}
 * paths keep Spring's default handling, and a blank {@code Accept} header counts as a browser request.
 */
class CodexNotFoundAdvicePathsTest {

    private final CodexViewMapper viewMapper = mock(CodexViewMapper.class);
    private final CodexNotFoundAdvice advice = new CodexNotFoundAdvice(viewMapper);

    @ParameterizedTest
    @ValueSource(strings = {"/api", "/admin", "/api/spells", "/admin/spells"})
    void apiAndAdminPathsKeepTheDefaultHandling(final String path) {
        NoResourceFoundException missing = missing(path);

        assertThatThrownBy(() -> advice.handleUnknownPath(missing, new MockHttpServletRequest("GET", path),
                new MockHttpServletResponse(), null, new ExtendedModelMap()))
                .isSameAs(missing);
        verifyNoInteractions(viewMapper);
    }

    @Test
    void aBlankAcceptHeaderRendersTheReaderNotFoundPage() throws NoResourceFoundException {
        NotFoundViewModel page = new NotFoundViewModel(null, "Entry Not Found", "missing");
        when(viewMapper.toNotFoundViewModel(isNull(), any(), any(), isNull())).thenReturn(page);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/apiary");
        request.addHeader(HttpHeaders.ACCEPT, "  ");
        MockHttpServletResponse response = new MockHttpServletResponse();
        ExtendedModelMap model = new ExtendedModelMap();

        String view = advice.handleUnknownPath(missing("/apiary"), request, response, null, model);

        assertThat(view).isEqualTo(CatalogPages.NOT_FOUND_VIEW);
        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(model.getAttribute("model")).isSameAs(page);
    }

    private static NoResourceFoundException missing(final String path) {
        return new NoResourceFoundException(HttpMethod.GET, path, path.substring(1));
    }
}
