/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.mapper.ArbitrationApiMapperImpl;
import de.paladinsinn.torg.dcis.api.security.SharedProfileAuthorities;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationCommand;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationJudgeConflictException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationShown;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationSubjectNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidArbitrationException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The HTTP mapping of the arbitration resource with mocked use cases in a standalone {@link MockMvc}: paging, the
 * mapping of bodies and results, UTC timestamps, the location of a new arbitration, and the problem responses. The
 * rules themselves are tested with the use cases ({@code ArbitrationService}).
 */
class ArbitrationApiControllerTest {
    private static final String BASE = "/api/arbitration";
    private static final String MEDIA_TYPE = OperativeApiController.MEDIA_TYPE;
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2027-01-15T19:00:00+01:00");
    private static final UUID ID = UUID.fromString("60000000-0000-4000-8000-0000000000a1");
    private static final UUID DEBRIEF = UUID.fromString("60000000-0000-4000-8000-0000000000b1");
    private static final UUID LOW = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID HIGH = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID JUDGE = UUID.fromString("00000000-0000-4000-8000-000000000003");

    private final ArbitrationQuery query = mock(ArbitrationQuery.class);
    private final ArbitrationCommand command = mock(ArbitrationCommand.class);
    private final TestingAuthenticationToken caller = new TestingAuthenticationToken("someone", null, "ROLE_ADMIN");

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        mvc = MockMvcBuilders.standaloneSetup(new ArbitrationApiController(query, command,
                        new ArbitrationApiMapperImpl(), new OperativeCallerFactory(SharedProfileAuthorities::profileIdOf)))
                .setControllerAdvice(new ApiExceptionHandler(TestLocalizer.create()))
                .build();
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static Arbitration.ArbitrationBuilder builder() {
        return Arbitration.builder().id(ID).version(3).name("SYN Arbitration").claim("Synthetic claim.")
                .subject(ArbitrationSubject.debrief(DEBRIEF)).startedBy(LOW).created(NOW).modified(NOW)
                .party(ArbitrationParty.of(HIGH, ArbitrationPartyRole.RESPONDENT))
                .party(ArbitrationParty.of(LOW, ArbitrationPartyRole.CLAIMANT));
    }

    private static Arbitration arbitration() {
        return builder().judge(JUDGE).judgeName("Judge Jane").judgeAssignedAt(NOW)
                .block(ArbitrationBlock.of(HIGH, LOW, JUDGE)).build();
    }

    private static String body(final String extra) {
        return "{\"name\":\"SYN Arbitration\",\"claim\":\"Synthetic claim.\"" + extra + "}";
    }

    @Test
    void theListLimitsThePageAndMapsTheSummaries() throws Exception {
        Arbitration concluded = arbitration().toBuilder().judgment("Done.").build();
        when(query.search(any(), any(), any())).thenReturn(new Page<>(List.of(arbitration(), concluded), 0, 100, 2));

        mvc.perform(get(BASE).queryParam("size", "500").accept(MEDIA_TYPE).principal(caller))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(ID.toString()))
                .andExpect(jsonPath("$.content[0].subject.type").value("DEBRIEF"))
                .andExpect(jsonPath("$.content[0].subject.first").doesNotExist())
                .andExpect(jsonPath("$.content[0].judge").value(JUDGE.toString()))
                .andExpect(jsonPath("$.content[0].judgeName").value("Judge Jane"))
                .andExpect(jsonPath("$.content[0].concluded").value(false))
                .andExpect(jsonPath("$.content[1].concluded").value(true))
                .andExpect(jsonPath("$.content[0].created").value("2027-01-15T18:00:00Z"))
                .andExpect(jsonPath("$.content[0].deleted").value(false))
                .andExpect(jsonPath("$.content[0].deletedAt").doesNotExist())
                .andExpect(jsonPath("$.totalPages").value(1));

        ArgumentCaptor<ArbitrationFilter> filter = ArgumentCaptor.forClass(ArbitrationFilter.class);
        ArgumentCaptor<PageRequest> page = ArgumentCaptor.forClass(PageRequest.class);
        verify(query).search(filter.capture(), page.capture(), any());
        assertThat(filter.getValue()).isEqualTo(ArbitrationFilter.active());
        assertThat(page.getValue().size()).isEqualTo(OperativeApiController.MAX_PAGE_SIZE);
    }

    @Test
    void theListTakesTheFlagsAndThePage() throws Exception {
        when(query.search(any(), any(), any())).thenReturn(new Page<>(List.of(), 1, 10, 0));

        mvc.perform(get(BASE).queryParam("includeConcluded", "true").queryParam("includeDeleted", "true")
                        .queryParam("page", "1").queryParam("size", "10").principal(caller))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1));

        ArgumentCaptor<ArbitrationFilter> filter = ArgumentCaptor.forClass(ArbitrationFilter.class);
        ArgumentCaptor<PageRequest> page = ArgumentCaptor.forClass(PageRequest.class);
        verify(query).search(filter.capture(), page.capture(), any());
        assertThat(filter.getValue()).isEqualTo(new ArbitrationFilter(true, true));
        assertThat(page.getValue()).isEqualTo(new PageRequest(1, 10));
    }

    @Test
    void anIllegalPageAnswers400() throws Exception {
        when(query.search(any(), any(), any())).thenThrow(new IllegalArgumentException("page"));

        mvc.perform(get(BASE).queryParam("page", "-1").principal(caller))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void theDetailMapsPartiesAndBlocklistSortedAndInUtc() throws Exception {
        when(query.findById(eq(ID), eq(false), any())).thenReturn(Optional.of(arbitration()));

        mvc.perform(get(BASE + "/" + ID).accept(MEDIA_TYPE).principal(caller))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").doesNotExist())
                .andExpect(jsonPath("$.claim").value("Synthetic claim."))
                .andExpect(jsonPath("$.judgeAssignedAt").value("2027-01-15T18:00:00Z"))
                .andExpect(jsonPath("$.modified").value("2027-01-15T18:00:00Z"))
                .andExpect(jsonPath("$.startedBy").value(LOW.toString()))
                .andExpect(jsonPath("$.parties[0].profile").value(LOW.toString()))
                .andExpect(jsonPath("$.parties[0].role").value("CLAIMANT"))
                .andExpect(jsonPath("$.parties[1].profile").value(HIGH.toString()))
                .andExpect(jsonPath("$.blocklist[0].first").value(LOW.toString()))
                .andExpect(jsonPath("$.blocklist[0].second").value(HIGH.toString()))
                .andExpect(jsonPath("$.blocklist[0].addedBy").value(JUDGE.toString()))
                .andExpect(jsonPath("$.judgment").doesNotExist());
    }

    @Test
    void aDeletedArbitrationCarriesTheDeletionTimestampInUtc() throws Exception {
        Arbitration deleted = arbitration().toBuilder().deleted(NOW).build();
        when(query.findById(eq(ID), eq(true), any())).thenReturn(Optional.of(deleted));

        mvc.perform(get(BASE + "/" + ID).queryParam("includeDeleted", "true").principal(caller))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true))
                .andExpect(jsonPath("$.deletedAt").value("2027-01-15T18:00:00Z"));
    }

    @Test
    void aMissingArbitrationAnswers404AndAMalformedIdAnswers400() throws Exception {
        when(query.findById(any(), anyBoolean(), any())).thenReturn(Optional.empty());

        mvc.perform(get(BASE + "/" + ID).principal(caller))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Not found"));
        mvc.perform(get(BASE + "/not-a-uuid").principal(caller)).andExpect(status().isBadRequest());
    }

    @Test
    void theDeletedRequestOfAPlayerAnswers403() throws Exception {
        when(query.findById(any(), eq(true), any())).thenThrow(new OperativeAccessDeniedException("x", null));

        mvc.perform(get(BASE + "/" + ID).queryParam("includeDeleted", "true").principal(caller))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Access denied"));
    }

    @Test
    void mayStartAsksTheUseCaseWithTheWholeSubject() throws Exception {
        when(query.mayStart(any(), any())).thenReturn(true);

        mvc.perform(get(BASE + "/may-start").queryParam("type", "BLOCKLIST_ENTRY").queryParam("id", ID.toString())
                        .queryParam("first", LOW.toString()).queryParam("second", HIGH.toString()).principal(caller))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true));

        verify(query).mayStart(eq(ArbitrationSubject.blocklistEntry(ID, LOW, HIGH)), any());
    }

    @Test
    void mayStartAnswersFalseAndRejectsAnUnknownType() throws Exception {
        when(query.mayStart(any(), any())).thenReturn(false);

        mvc.perform(get(BASE + "/may-start").queryParam("type", "REPORT").queryParam("id", ID.toString())
                        .principal(caller))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(false));
        mvc.perform(get(BASE + "/may-start").queryParam("type", "NOTHING").queryParam("id", ID.toString())
                        .principal(caller))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createTakesNameClaimSubjectAndHistoryEntryAndAnswers201WithTheLocation() throws Exception {
        when(command.create(any(), any(), any())).thenReturn(arbitration());

        mvc.perform(post(BASE).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).principal(caller)
                        .content(body(",\"version\":9,\"historyEntry\":\"Because\",\"subject\":{\"type\":\"DEBRIEF\","
                                + "\"id\":\"" + DEBRIEF + "\"}")))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "http://localhost" + BASE + "/" + ID))
                .andExpect(jsonPath("$.id").value(ID.toString()));

        ArgumentCaptor<Arbitration> draft = ArgumentCaptor.forClass(Arbitration.class);
        ArgumentCaptor<OperativeCaller> who = ArgumentCaptor.forClass(OperativeCaller.class);
        verify(command).create(draft.capture(), eq("Because"), who.capture());
        assertThat(draft.getValue().getName()).isEqualTo("SYN Arbitration");
        assertThat(draft.getValue().getClaim()).isEqualTo("Synthetic claim.");
        assertThat(draft.getValue().getSubject()).isEqualTo(ArbitrationSubject.debrief(DEBRIEF));
        assertThat(draft.getValue().getVersion()).isNull();
        assertThat(draft.getValue().getParties()).isEmpty();
    }

    @Test
    void createWithoutSubjectPassesAnEmptySubjectOn() throws Exception {
        when(command.create(any(), any(), any())).thenThrow(new InvalidArbitrationException(
                List.of(Violation.of("subject", Violation.REQUIRED))));

        mvc.perform(post(BASE).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).principal(caller).content(body("")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Invalid arbitration"))
                .andExpect(jsonPath("$.violations[0].field").value("subject"))
                .andExpect(jsonPath("$.violations[0].code").value(Violation.REQUIRED));

        ArgumentCaptor<Arbitration> draft = ArgumentCaptor.forClass(Arbitration.class);
        verify(command).create(draft.capture(), isNull(), any());
        assertThat(draft.getValue().getSubject()).isNull();
    }

    @Test
    void anUnknownSubjectAnswers404() throws Exception {
        when(command.create(any(), any(), any())).thenThrow(
                new ArbitrationSubjectNotFoundException(ArbitrationSubjectType.REPORT, DEBRIEF));

        mvc.perform(post(BASE).contentType(MEDIA_TYPE).principal(caller).content(body("")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Not found"));
    }

    @Test
    void anUnreadableBodyAnswers400() throws Exception {
        mvc.perform(post(BASE).contentType(MEDIA_TYPE).principal(caller).content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateAppliesNameClaimAndPartiesToTheStoredArbitration() throws Exception {
        when(query.findById(eq(ID), eq(false), any())).thenReturn(Optional.of(arbitration()));
        when(command.update(eq(ID), any(), any(), any(), any())).thenReturn(arbitration());

        mvc.perform(put(BASE + "/" + ID).contentType(MEDIA_TYPE).principal(caller)
                        .content("{\"version\":9,\"name\":\"New name\",\"claim\":\"New claim\","
                                + "\"historyEntry\":\"Why\",\"parties\":[{\"profile\":\"" + HIGH
                                + "\",\"role\":\"WITNESS\"}]}"))
                .andExpect(status().isOk());

        ArgumentCaptor<Arbitration> changes = ArgumentCaptor.forClass(Arbitration.class);
        verify(command).update(eq(ID), changes.capture(), any(), eq("Why"), any());
        assertThat(changes.getValue().getName()).isEqualTo("New name");
        assertThat(changes.getValue().getClaim()).isEqualTo("New claim");
        assertThat(changes.getValue().getVersion()).as("a sent version has no effect").isEqualTo(3);
        assertThat(changes.getValue().getSubject()).isEqualTo(ArbitrationSubject.debrief(DEBRIEF));
        assertThat(changes.getValue().getParties()).extracting(ArbitrationParty::getProfile, ArbitrationParty::getRole)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(HIGH, ArbitrationPartyRole.WITNESS));
    }

    @Test
    void updateKeepsThePartiesIfTheBodyNamesNone() throws Exception {
        when(query.findById(eq(ID), eq(false), any())).thenReturn(Optional.of(arbitration()));
        when(command.update(eq(ID), any(), any(), any(), any())).thenReturn(arbitration());

        mvc.perform(put(BASE + "/" + ID).contentType(MEDIA_TYPE).principal(caller).content(body("")))
                .andExpect(status().isOk());

        ArgumentCaptor<Arbitration> changes = ArgumentCaptor.forClass(Arbitration.class);
        verify(command).update(eq(ID), changes.capture(), any(), isNull(), any());
        assertThat(changes.getValue().getParties()).hasSize(2);
    }

    @Test
    void updateOfAMissingArbitrationAnswers404AndTwoSavesAtTheSameMomentAnswer409() throws Exception {
        when(query.findById(eq(ID), eq(false), any())).thenReturn(Optional.empty());
        mvc.perform(put(BASE + "/" + ID).contentType(MEDIA_TYPE).principal(caller).content(body("")))
                .andExpect(status().isNotFound());

        when(query.findById(eq(ID), eq(false), any())).thenReturn(Optional.of(arbitration()));
        when(command.update(any(), any(), any(), any(), any()))
                .thenThrow(new ConcurrentChangeException(HistoryOwnerType.ARBITRATION, ID, 3, 4));
        mvc.perform(put(BASE + "/" + ID).contentType(MEDIA_TYPE).principal(caller).content(body("")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Changed concurrently"));
    }

    @Test
    void concludeRecordsTheJudgment() throws Exception {
        when(command.conclude(any(), any(), any(), any(), any()))
                .thenReturn(arbitration().toBuilder().judgment("Done.").build());

        mvc.perform(post(BASE + "/" + ID + "/conclude").contentType(MEDIA_TYPE).principal(caller)
                        .content("{\"judgment\":\"Done.\",\"historyEntry\":\"Final\",\"expected\":{\"claim\":\"C\","
                                + "\"parties\":[null,\"" + HIGH + "\"],\"judgment\":\"Old\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.judgment").value("Done."))
                .andExpect(jsonPath("$.concluded").value(true));

        // Without the expected state, the request matches no arbitration.
        for (String expected : List.of("", ",\"expected\":{}")) {
            mvc.perform(post(BASE + "/" + ID + "/conclude").contentType(MEDIA_TYPE).principal(caller)
                    .content("{\"judgment\":\"Blind.\"" + expected + "}")).andExpect(status().isOk());
        }
        verify(command, org.mockito.Mockito.times(2)).conclude(eq(ID), eq("Blind."), eq(ArbitrationShown.NOTHING), isNull(), any());
        verify(command).conclude(eq(ID), eq("Done."), eq(new ArbitrationShown("C", Set.of(HIGH), "Old")),
                eq("Final"), any());
    }

    @Test
    void deleteAnswers204AndAForbiddenCallerAnswers403() throws Exception {
        mvc.perform(delete(BASE + "/" + ID).principal(caller)).andExpect(status().isNoContent());
        verify(command).delete(eq(ID), any());

        org.mockito.Mockito.doThrow(new OperativeAccessDeniedException("x", null)).when(command).delete(any(), any());
        mvc.perform(delete(BASE + "/" + ID).principal(caller)).andExpect(status().isForbidden());
    }

    @Test
    void restoreReturnsTheActiveArbitration() throws Exception {
        when(command.restore(eq(ID), any())).thenReturn(arbitration());

        mvc.perform(post(BASE + "/" + ID + "/restore").principal(caller))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(false));
    }

    @Test
    void assignJudgeAnswers409WithoutDetailsForABarredJudge() throws Exception {
        when(command.assignJudge(any(), any(), any(), any())).thenReturn(arbitration());
        mvc.perform(put(BASE + "/" + ID + "/judge").contentType(MEDIA_TYPE).principal(caller)
                        .content("{\"judge\":\"" + JUDGE + "\",\"expectedJudge\":\"" + HIGH + "\"}"))
                .andExpect(status().isOk());
        verify(command).assignJudge(eq(ID), eq(JUDGE), eq(HIGH), any());

        when(command.assignJudge(any(), any(), any(), any())).thenThrow(new ArbitrationJudgeConflictException(ID));
        mvc.perform(put(BASE + "/" + ID + "/judge").contentType(MEDIA_TYPE).principal(caller)
                        .content("{\"judge\":\"" + JUDGE + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Judge not possible"))
                .andExpect(jsonPath("$.violations").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(
                        ID.toString()))));
    }

    @Test
    void theBlocklistIsAddedAndRemoved() throws Exception {
        when(command.addBlock(any(), any(), any(), any())).thenReturn(arbitration());
        when(command.removeBlock(any(), any(), any(), any())).thenReturn(arbitration());

        mvc.perform(post(BASE + "/" + ID + "/blocklist").contentType(MEDIA_TYPE).principal(caller)
                        .content("{\"first\":\"" + LOW + "\",\"second\":\"" + HIGH + "\"}"))
                .andExpect(status().isOk());
        verify(command).addBlock(eq(ID), eq(LOW), eq(HIGH), any());

        mvc.perform(delete(BASE + "/" + ID + "/blocklist").queryParam("first", HIGH.toString())
                        .queryParam("second", LOW.toString()).principal(caller))
                .andExpect(status().isOk());
        verify(command).removeBlock(eq(ID), eq(HIGH), eq(LOW), any());
        mvc.perform(delete(BASE + "/" + ID + "/blocklist").principal(caller)).andExpect(status().isBadRequest());
    }

    @Test
    void aMissingArbitrationOfACommandAnswers404() throws Exception {
        when(command.restore(any(), any())).thenThrow(new ArbitrationNotFoundException(ID));

        mvc.perform(post(BASE + "/" + ID + "/restore").principal(caller)).andExpect(status().isNotFound());
    }

    @Test
    void problemTextsAreTranslated() throws Exception {
        when(command.restore(any(), any())).thenThrow(new ArbitrationNotFoundException(ID));
        LocaleContextHolder.setLocale(Locale.GERMAN);

        mvc.perform(post(BASE + "/" + ID + "/restore").principal(caller).header(HttpHeaders.ACCEPT_LANGUAGE, "de"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Nicht gefunden"))
                .andExpect(jsonPath("$.detail").value(
                        "Das Schiedsverfahren existiert nicht, oder Sie dürfen es nicht sehen."));
    }
}
