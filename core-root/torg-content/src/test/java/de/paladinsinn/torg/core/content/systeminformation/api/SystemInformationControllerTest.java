/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import de.paladinsinn.torg.core.application.systeminformation.InvalidSystemInformationException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationAccessDeniedException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationConflictException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationDraft;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationNotFoundException;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationPage;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationStatus;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractRequest;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The REST API of the system information against its authoritative OpenAPI contract (ADR-006, ADR-059): every response
 * of these tests is validated against the contract, the request bodies as well.
 */
@ExtendWith(MockitoExtension.class)
class SystemInformationControllerTest {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "system-information-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = SystemInformationController.MEDIA_TYPE;
    private static final String BASE = "/api/system-information";
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-24T12:00:00Z");
    private static final String BODY = "{\"texts\":{\"en\":\"Maintenance\",\"de\":\"Wartung\"},"
            + "\"start\":\"2026-12-24T00:00:00Z\",\"end\":\"2026-12-26T22:59:59Z\",\"version\":3}";

    private static OpenApiContract contract;

    @Mock
    private SystemInformationQuery query;
    @Mock
    private SystemInformationCommand command;
    private MockMvc mvc;
    private final UUID id = UUID.fromString("5e000000-0000-4000-8000-000000000001");

    @BeforeAll
    static void loadContract() {
        contract = OpenApiContract.load(SPECIFICATION);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new SystemInformationController(query, command,
                new SystemInformationDtoMapperImpl(), new TorgSystemInformationProperties(),
                Clock.fixed(Instant.from(NOW), ZoneOffset.UTC))).build();
    }

    private static Authentication admin() {
        return new TestingAuthenticationToken("jane", "n/a", "ROLE_ADMIN");
    }

    private static Authentication player() {
        return new TestingAuthenticationToken("joe", "n/a", "ROLE_PLAYER");
    }

    private SystemInformation message(final SystemInformationStatus status) {
        var texts = new LinkedHashMap<String, String>();
        texts.put("en", "Maintenance on **Saturday**");
        texts.put("de", "Wartung am Samstag");
        return SystemInformation.builder().id(id).texts(texts).start(NOW.minusHours(1)).end(null).status(status)
                .created(NOW.minusDays(1)).modified(NOW.minusHours(2))
                .archived(status == SystemInformationStatus.ARCHIVED ? NOW.minusHours(1) : null).version(3L).build();
    }

    /** Performs the request, checks the status, and validates the request body and the response. */
    private MockHttpServletResponse call(final MockHttpServletRequestBuilder request, final int status,
                                         final String requestBody) throws Exception {
        var result = mvc.perform(request).andReturn();
        var response = result.getResponse();
        var path = result.getRequest().getRequestURI();
        var method = result.getRequest().getMethod();
        assertThat(response.getStatus()).as("status of %s %s: %s", method, path, response.getContentAsString())
                .isEqualTo(status);
        var builder = ContractResponse.status(response.getStatus());
        if (response.getContentType() != null) {
            builder.contentType(response.getContentType());
        }
        if (!response.getContentAsString().isEmpty()) {
            builder.body(response.getContentAsString());
        }
        for (String header : response.getHeaderNames()) {
            builder.header(header, response.getHeaders(header).toArray(String[]::new));
        }
        assertThat(contract.validateResponse(path, method, builder.build())).as("contract violations of the response")
                .isEmpty();
        if (requestBody != null) {
            var contractRequest = ContractRequest.builder(method, path).header("Authorization", "Bearer token")
                    .contentType(MEDIA_TYPE).body(requestBody).build();
            assertThat(contract.validateRequest(contractRequest)).as("contract violations of the request").isEmpty();
        }
        return response;
    }

    @Test
    void theContractIsUsable() {
        assertThat(contract.problems()).isEmpty();
        assertThat(contract.openApi().getInfo().getVersion()).isEqualTo("1.1.0");
    }

    @Test
    void readingTheCurrentMessageNeedsAnAdmin() throws Exception {
        call(get(BASE + "/current").accept(MEDIA_TYPE), 401, null);
        call(get(BASE + "/current").accept(MEDIA_TYPE).principal(player()), 403, null);
        verifyNoInteractions(query);
    }

    @Test
    void anonymousAndUnauthenticatedTokensAreNoLogin() throws Exception {
        var anonymous = new AnonymousAuthenticationToken("key", "anonymous",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
        var unauthenticated = new TestingAuthenticationToken("jane", "n/a", "ROLE_ADMIN");
        unauthenticated.setAuthenticated(false);

        call(get(BASE + "/current").accept(MEDIA_TYPE).principal(anonymous), 401, null);
        call(get(BASE + "/current").accept(MEDIA_TYPE).principal(unauthenticated), 401, null);
    }

    @Test
    void readsTheCurrentMessageInUtc() throws Exception {
        when(query.findCurrent()).thenReturn(Optional.of(message(SystemInformationStatus.CURRENT)));

        var body = call(get(BASE + "/current").accept(MEDIA_TYPE).principal(admin()), 200, null)
                .getContentAsString();

        assertThat(body).contains("\"status\":\"current\"", "\"start\":\"2026-12-24T11:00:00Z\"", "\"shown\":true",
                "\"version\":3", "Maintenance on **Saturday**").doesNotContain("\"end\"", "\"archived\"");
    }

    @Test
    void answers404WithoutACurrentMessage() throws Exception {
        when(query.findCurrent()).thenReturn(Optional.empty());
        when(command.withdraw(any())).thenReturn(Optional.empty());

        call(get(BASE + "/current").accept(MEDIA_TYPE).principal(admin()), 404, null);
        call(delete(BASE + "/current").principal(admin()), 404, null);
    }

    @Test
    void publishCreatesTheCurrentMessage() throws Exception {
        when(command.publish(any(), any())).thenReturn(message(SystemInformationStatus.CURRENT));

        var response = call(post(BASE).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content(BODY).principal(admin()),
                201, BODY);

        assertThat(response.getHeader("Location")).isEqualTo("http://localhost" + BASE + "/" + id);
        var draft = ArgumentCaptor.forClass(SystemInformationDraft.class);
        var caller = ArgumentCaptor.forClass(SystemInformationCaller.class);
        verify(command).publish(draft.capture(), caller.capture());
        assertThat(draft.getValue().texts()).containsEntry("de", "Wartung");
        assertThat(draft.getValue().start()).isEqualTo(OffsetDateTime.parse("2026-12-24T00:00:00Z"));
        assertThat(draft.getValue().end()).isEqualTo(OffsetDateTime.parse("2026-12-26T22:59:59Z"));
        assertThat(caller.getValue()).isEqualTo(new SystemInformationCaller("jane", true));
    }

    @Test
    void publishPassesThePlayerOnAndAnswers403() throws Exception {
        when(command.publish(any(), eq(new SystemInformationCaller("joe", false))))
                .thenThrow(new SystemInformationAccessDeniedException("no admin"));

        call(post(BASE).contentType(MEDIA_TYPE).content(BODY).principal(player()), 403, BODY);
    }

    @Test
    void publishAnswers400WithTheViolations() throws Exception {
        when(command.publish(any(), any())).thenThrow(new InvalidSystemInformationException(List.of(
                new SystemInformationViolation("texts.en", SystemInformationViolation.REQUIRED, "missing"))));

        var body = call(post(BASE).contentType(MEDIA_TYPE).content(BODY).principal(admin()), 400, BODY)
                .getContentAsString();

        assertThat(body).contains("violation.required", "texts.en");
    }

    @Test
    void publishRejectsLocalTimestamps() throws Exception {
        var local = "{\"texts\":{\"en\":\"x\"},\"start\":\"2026-12-24T00:00:00+01:00\"}";
        var broken = "{\"texts\":{\"en\":\"x\"},\"end\":\"tomorrowZ\"}";

        assertThat(call(post(BASE).contentType(MEDIA_TYPE).content(local).principal(admin()), 400, local)
                .getContentAsString()).contains("violation.date-time", "\"field\":\"start\"");
        assertThat(call(post(BASE).contentType(MEDIA_TYPE).content(broken).principal(admin()), 400, broken)
                .getContentAsString()).contains("violation.date-time", "\"field\":\"end\"");
        verifyNoInteractions(command);
    }

    @Test
    void publishAcceptsEmptyTimestampsAndPlainJson() throws Exception {
        var open = "{\"texts\":{\"en\":\"x\"},\"start\":\"\"}";
        when(command.publish(any(), any())).thenReturn(message(SystemInformationStatus.CURRENT));

        call(post(BASE).contentType("application/json").content(open).principal(admin()), 201, open);

        var draft = ArgumentCaptor.forClass(SystemInformationDraft.class);
        verify(command).publish(draft.capture(), any());
        assertThat(draft.getValue().start()).isNull();
        assertThat(draft.getValue().end()).isNull();
    }

    @Test
    void publishAnswers409OnAConflict() throws Exception {
        when(command.publish(any(), any())).thenThrow(new SystemInformationConflictException("two current"));

        call(post(BASE).contentType(MEDIA_TYPE).content(BODY).principal(admin()), 409, BODY);
    }

    @Test
    void deleteArchivesTheCurrentMessage() throws Exception {
        when(command.withdraw(any())).thenReturn(Optional.of(message(SystemInformationStatus.ARCHIVED)));

        call(delete(BASE + "/current").principal(admin()), 204, null);
    }

    @Test
    void listsTheOldMessages() throws Exception {
        when(query.findHistory(eq(1), eq(5), any())).thenReturn(new SystemInformationPage(
                List.of(message(SystemInformationStatus.ARCHIVED)), 1, 5, 6));

        var body = call(get(BASE + "/history").param("page", "1").param("size", "5").accept(MEDIA_TYPE)
                .principal(admin()), 200, null).getContentAsString();

        assertThat(body).contains("\"excerpt\":\"Maintenance on **Saturday**\"", "\"totalPages\":2",
                "\"status\":\"archived\"", "\"archived\":\"2026-12-24T11:00:00Z\"");
    }

    @Test
    void theHistoryUsesTheDefaultPage() throws Exception {
        when(query.findHistory(anyInt(), anyInt(), any())).thenReturn(new SystemInformationPage(List.of(), 0, 20, 0));

        call(get(BASE + "/history").accept(MEDIA_TYPE).principal(admin()), 200, null);

        verify(query).findHistory(eq(0), eq(20), any());
    }

    /** The web pages show up to 500 old messages, the API at most 100 (ADR-054). */
    @Test
    void theHistoryOfTheApiHasAtMostOneHundredMessagesOnAPage() throws Exception {
        when(query.findHistory(anyInt(), anyInt(), any())).thenReturn(new SystemInformationPage(List.of(), 0, 100, 0));

        call(get(BASE + "/history").param("size", "500").accept(MEDIA_TYPE).principal(admin()), 200, null);

        verify(query).findHistory(eq(0), eq(100), any());
    }

    @Test
    void readsOneMessage() throws Exception {
        when(query.findById(eq(id), any())).thenReturn(Optional.of(message(SystemInformationStatus.ARCHIVED)));

        var body = call(get(BASE + "/" + id).accept(MEDIA_TYPE).principal(admin()), 200, null).getContentAsString();

        assertThat(body).contains("\"shown\":false", "\"status\":\"archived\"");
    }

    @Test
    void answers404ForAnUnknownMessage() throws Exception {
        when(query.findById(eq(id), any())).thenReturn(Optional.empty());

        call(get(BASE + "/" + id).accept(MEDIA_TYPE).principal(admin()), 404, null);
    }

    @Test
    void editChangesAMessageWithItsVersion() throws Exception {
        when(command.edit(eq(id), eq(3L), any(), any())).thenReturn(message(SystemInformationStatus.CURRENT));

        call(put(BASE + "/" + id).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content(BODY).principal(admin()), 200,
                BODY);
    }

    @Test
    void editAnswers409And404() throws Exception {
        when(command.edit(eq(id), eq(3L), any(), any())).thenThrow(new SystemInformationConflictException("stale"));
        call(put(BASE + "/" + id).contentType(MEDIA_TYPE).content(BODY).principal(admin()), 409, BODY);

        var unknown = UUID.fromString("5e000000-0000-4000-8000-000000000002");
        when(command.edit(eq(unknown), eq(3L), any(), any())).thenThrow(new SystemInformationNotFoundException(unknown));
        call(put(BASE + "/" + unknown).contentType(MEDIA_TYPE).content(BODY).principal(admin()), 404, BODY);
    }
}
