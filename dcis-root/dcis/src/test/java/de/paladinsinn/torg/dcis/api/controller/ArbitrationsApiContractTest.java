/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.dcis.api.mapper.ArbitrationApiMapperImpl;
import de.paladinsinn.torg.dcis.api.security.SharedProfileAuthorities;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationCommand;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationJudgeConflictException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidArbitrationException;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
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
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The responses of the arbitration controller against the authoritative contract
 * {@code arbitrations-api.openapi.yaml} (ADR-006, ADR-008, ADR-060), with mocked use cases: the media types, the
 * schemas, the headers, and the problem details. The end-to-end run with the database is
 * {@code ArbitrationsApiContractIT}.
 */
class ArbitrationsApiContractTest {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "arbitrations-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = OperativeApiController.MEDIA_TYPE;
    private static final String BASE = "/api/arbitration";
    private static final UUID ID = UUID.fromString("60000000-0000-4000-8000-0000000000a1");
    private static final UUID ONE = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID TWO = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2027-01-15T19:00:00+01:00");

    private static OpenApiContract contract;

    private final ArbitrationQuery query = mock(ArbitrationQuery.class);
    private final ArbitrationCommand command = mock(ArbitrationCommand.class);
    private final TestingAuthenticationToken caller = new TestingAuthenticationToken("someone", null, "ROLE_ADMIN");
    private MockMvc mvc;

    @BeforeAll
    static void loadContract() {
        contract = OpenApiContract.load(SPECIFICATION);
    }

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        mvc = MockMvcBuilders.standaloneSetup(new ArbitrationApiController(query, command,
                        new ArbitrationApiMapperImpl(), new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf)))
                .setControllerAdvice(new ApiExceptionHandler(TestLocalizer.create())).build();
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static Arbitration arbitration() {
        return Arbitration.builder().id(ID).version(3).name("SYN Arbitration").claim("Synthetic claim.")
                .subject(ArbitrationSubject.blocklistEntry(ID, ONE, TWO)).startedBy(ONE).startedByName("One")
                .judge(TWO).judgeName("Two").judgeAssignedAt(NOW).judgment("Done.").created(NOW).modified(NOW)
                .deleted(NOW).party(ArbitrationParty.of(ONE, ArbitrationPartyRole.CLAIMANT))
                .block(ArbitrationBlock.of(ONE, TWO, TWO)).build();
    }

    private void validated(final RequestBuilder request, final int status) throws Exception {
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
    }

    @Test
    void theSpecificationIsValid() {
        assertThat(contract.problems()).isEmpty();
    }

    @Test
    void theResponsesFollowTheContract() throws Exception {
        when(query.search(any(), any(), any())).thenReturn(new Page<>(List.of(arbitration()), 0, 20, 1));
        when(query.findById(any(), anyBoolean(), any())).thenReturn(Optional.of(arbitration()));
        when(query.mayStart(any(), any())).thenReturn(true);
        when(command.create(any(), any(), any())).thenReturn(arbitration());
        when(command.update(any(), any(), any(), any(), any())).thenReturn(arbitration());
        when(command.conclude(any(), any(), any(), any(), any())).thenReturn(arbitration());
        when(command.restore(any(), any())).thenReturn(arbitration());
        when(command.assignJudge(any(), any(), any(), any())).thenReturn(arbitration());
        when(command.addBlock(any(), any(), any(), any())).thenReturn(arbitration());
        when(command.removeBlock(any(), any(), any(), any())).thenReturn(arbitration());
        String write = "{\"name\":\"N\",\"claim\":\"C\",\"subject\":{\"type\":\"DEBRIEF\",\"id\":\"" + ID + "\"}}";

        validated(get(BASE).accept(MEDIA_TYPE).principal(caller), 200);
        validated(get(BASE + "/" + ID).accept(MEDIA_TYPE).principal(caller), 200);
        validated(get(BASE + "/may-start").queryParam("type", "REPORT").queryParam("id", ID.toString())
                .accept(MEDIA_TYPE).principal(caller), 200);
        validated(post(BASE).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).principal(caller).content(write), 201);
        validated(put(BASE + "/" + ID).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).principal(caller).content(write),
                200);
        validated(post(BASE + "/" + ID + "/conclude").contentType(MEDIA_TYPE).accept(MEDIA_TYPE).principal(caller)
                .content("{\"judgment\":\"Done.\",\"expected\":{\"claim\":\"C\",\"parties\":[\"" + ONE + "\"]}}"), 200);
        validated(post(BASE + "/" + ID + "/restore").accept(MEDIA_TYPE).principal(caller), 200);
        validated(put(BASE + "/" + ID + "/judge").contentType(MEDIA_TYPE).accept(MEDIA_TYPE).principal(caller)
                .content("{\"judge\":\"" + TWO + "\"}"), 200);
        validated(post(BASE + "/" + ID + "/blocklist").contentType(MEDIA_TYPE).accept(MEDIA_TYPE).principal(caller)
                .content("{\"first\":\"" + ONE + "\",\"second\":\"" + TWO + "\"}"), 200);
        validated(delete(BASE + "/" + ID + "/blocklist").queryParam("first", ONE.toString())
                .queryParam("second", TWO.toString()).accept(MEDIA_TYPE).principal(caller), 200);
        validated(delete(BASE + "/" + ID).principal(caller), 204);
    }

    @Test
    void theProblemsFollowTheContract() throws Exception {
        when(query.findById(any(), anyBoolean(), any())).thenReturn(Optional.empty());
        validated(get(BASE + "/" + ID).accept(MEDIA_TYPE).principal(caller), 404);
        validated(get(BASE + "/not-a-uuid").principal(caller), 400);

        when(command.update(any(), any(), any(), any(), any()))
                .thenThrow(new ConcurrentChangeException(HistoryOwnerType.ARBITRATION, ID, 1, 2));
        when(query.findById(any(), anyBoolean(), any())).thenReturn(Optional.of(arbitration()));
        validated(put(BASE + "/" + ID).contentType(MEDIA_TYPE).principal(caller).content("{\"name\":\"N\"}"), 409);

        when(command.assignJudge(any(), any(), any(), any())).thenThrow(new ArbitrationJudgeConflictException(ID));
        validated(put(BASE + "/" + ID + "/judge").contentType(MEDIA_TYPE).principal(caller)
                .content("{\"judge\":\"" + TWO + "\"}"), 409);

        when(command.create(any(), any(), any())).thenThrow(
                new InvalidArbitrationException(List.of(Violation.of("claim", Violation.REQUIRED))));
        validated(post(BASE).contentType(MEDIA_TYPE).principal(caller).content("{\"name\":\"N\"}"), 422);
    }
}
