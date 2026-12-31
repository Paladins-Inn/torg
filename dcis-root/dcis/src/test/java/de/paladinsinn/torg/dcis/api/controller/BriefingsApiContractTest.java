/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import de.paladinsinn.torg.dcis.api.mapper.BriefingHandlerBlockApiMapperImpl;
import de.paladinsinn.torg.dcis.api.security.SharedProfileAuthorities;
import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockCommand;
import de.paladinsinn.torg.dcis.application.port.in.BriefingHandlerBlockQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.HandlerEntry;
import de.paladinsinn.torg.dcis.application.port.in.InvalidBriefingException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The responses of the handler blocks of a briefing against the authoritative contract
 * {@code briefings-api.openapi.yaml} (ADR-006, ADR-008, ADR-056), with mocked use cases: the media types, the schemas,
 * the headers, and the problem details.
 */
class BriefingsApiContractTest {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "briefings-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = OperativeApiController.MEDIA_TYPE;
    private static final UUID ID = UUID.fromString("60000000-0000-4000-8000-0000000000b1");
    private static final UUID HANDLER = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID HIDDEN = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final String BASE = "/api/briefing/" + ID + "/blocked-handlers";

    private static OpenApiContract contract;

    private final BriefingHandlerBlockQuery query = mock(BriefingHandlerBlockQuery.class);
    private final BriefingHandlerBlockCommand command = mock(BriefingHandlerBlockCommand.class);
    private final TestingAuthenticationToken caller = new TestingAuthenticationToken("someone", null, "ROLE_ADMIN");
    private MockMvc mvc;

    @BeforeAll
    static void loadContract() {
        contract = OpenApiContract.load(SPECIFICATION);
    }

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        mvc = MockMvcBuilders.standaloneSetup(new BriefingHandlerBlockApiController(query, command,
                        new BriefingHandlerBlockApiMapperImpl(),
                        new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf)))
                .setControllerAdvice(new ApiExceptionHandler(TestLocalizer.create())).build();
        when(query.blockedHandlers(any(), any(), any())).thenReturn(List.of(
                new HandlerEntry(HANDLER, "SYN Handler", List.of("SYN Operative")),
                new HandlerEntry(HIDDEN, null, List.of())));
        when(query.blockableHandlers(any(), any(), any())).thenReturn(List.of());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private MockHttpServletResponse validated(final RequestBuilder request, final int status) throws Exception {
        var result = mvc.perform(request).andReturn();
        MockHttpServletResponse response = result.getResponse();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(status);
        ContractResponse.Builder builder = ContractResponse.status(response.getStatus());
        if (response.getContentType() != null) {
            builder.contentType(response.getContentType());
        }
        if (!response.getContentAsString().isEmpty()) {
            builder.body(response.getContentAsString());
        }
        for (String header : response.getHeaderNames()) {
            builder.header(header, response.getHeaders(header).toArray(String[]::new));
        }
        assertThat(contract.validateResponse(result.getRequest().getRequestURI(), result.getRequest().getMethod(),
                builder.build())).as(response.getContentAsString()).isEmpty();
        return response;
    }

    @Test
    void theSpecificationIsValid() {
        assertThat(contract.problems()).isEmpty();
    }

    @Test
    void theResponsesFollowTheContract() throws Exception {
        String body = validated(get(BASE).queryParam("faction", "syn-alpha").accept(MEDIA_TYPE).principal(caller),
                200).getContentAsString();
        assertThat(body).contains("SYN Handler").doesNotContain("\"name\":null");

        validated(post(BASE).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).principal(caller)
                .content("{\"handler\":\"" + HANDLER + "\"}"), 200);
        validated(delete(BASE + "/" + HANDLER).accept(MEDIA_TYPE).principal(caller), 200);

        verify(query).blockedHandlers(eq("syn-alpha"), eq(ID), any());
        verify(command).block(eq(null), eq(ID), eq(HANDLER), any());
        verify(command).unblock(eq(null), eq(ID), eq(HANDLER), any());
    }

    @Test
    void theProblemsFollowTheContract() throws Exception {
        validated(get("/api/briefing/not-a-uuid/blocked-handlers").principal(caller), 400);

        when(query.blockedHandlers(any(), any(), any())).thenThrow(new BriefingNotFoundException(null, ID));
        validated(get(BASE).accept(MEDIA_TYPE).principal(caller), 404);

        when(command.unblock(any(), any(), any(), any())).thenThrow(new OperativeAccessDeniedException("someone", ID));
        validated(delete(BASE + "/" + HANDLER).principal(caller), 403);

        when(command.block(any(), any(), any(), any())).thenThrow(new InvalidBriefingException(
                List.of(Violation.of("handler", Violation.UNKNOWN_HANDLER, HANDLER))));
        validated(post(BASE).contentType(MEDIA_TYPE).principal(caller).content("{\"handler\":\"" + HANDLER + "\"}"),
                422);
    }
}
