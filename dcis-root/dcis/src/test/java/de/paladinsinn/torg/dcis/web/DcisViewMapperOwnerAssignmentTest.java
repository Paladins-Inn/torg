/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.AssignOwnerView;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.OperativeFormInput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The owner assignment, the owner for judges, the history form of a frozen operative, and the hidden version of the
 * edit form as the pages show them (ADR-041, to-do 37). All data is synthetic.
 */
class DcisViewMapperOwnerAssignmentTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T08:00:00Z"), ZoneOffset.UTC);
    private static final UUID OWNER = UUID.fromString("90000000-0000-4000-8000-0000000000a1");
    private static final OperativeCaller JUDGE = new OperativeCaller("syn-judge", Set.of("JUDGE"));
    private static final OperativeCaller ADMIN = new OperativeCaller("syn-admin", Set.of("ADMIN"));
    private static final OperativeCaller ORGA = new OperativeCaller("syn-orga", Set.of("ORGA"));
    private static final OperativeCaller HANDLER = new OperativeCaller("syn-handler", Set.of("HANDLER"),
            UUID.fromString("90000000-0000-4000-8000-0000000000a2"));

    private final MessageLocalizer t = TestLocalizer.create();
    private final HistoryQuery history = mock(HistoryQuery.class);
    private DcisViewMapper mapper;
    private Frame frame;
    private Operative owned;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        CatalogReferencePort catalog = mock(CatalogReferencePort.class);
        when(catalog.factions()).thenReturn(List.of("delphi-council"));
        when(catalog.cosms()).thenReturn(List.of("core-earth"));
        when(history.defaultText(HistoryOwnerType.OPERATIVE, HistoryAction.OWNER_ASSIGNED))
                .thenReturn("Assigned operative to a new owner");
        mapper = new DcisViewMapper(t, new Factions(catalog, "delphi-council"), mock(FactionQuery.class), history);
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "syn-judge", null, "/ctx/operative", List.of());
        owned = Operative.newFor(OWNER, CLOCK).toBuilder().name("Syn-Runner").ownerName("Syn Player").version(6)
                .build();
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void judgesSeeTheOwnerAndJudgesAndAdminsTheActionOnAnAssignableOperativeOnly() {
        Operative ownerless = owned.pseudonymize(CLOCK).reactivate(CLOCK);

        assertThat(mapper.detail(frame, owned, JUDGE).owner()).isEqualTo("Syn Player");
        assertThat(mapper.detail(frame, owned, JUDGE).canAssignOwner()).isFalse();
        assertThat(mapper.detail(frame, owned.pseudonymize(CLOCK), ADMIN).canAssignOwner()).isFalse();
        assertThat(mapper.detail(frame, ownerless, JUDGE).canAssignOwner()).isTrue();
        assertThat(mapper.detail(frame, ownerless, ADMIN).canAssignOwner()).isTrue();
        assertThat(mapper.detail(frame, ownerless, ORGA).canAssignOwner()).isFalse();
        assertThat(mapper.detail(frame, ownerless, JUDGE).assignOwnerUrl())
                .isEqualTo("/ctx/operative/" + ownerless.getId() + "/owner");
    }

    @Test
    void theAssignmentPageListsTheCandidatesAndKeepsTheInput() {
        UserProfile carol = UserProfile.newFor("https://sso.example.invalid", "sub-carol", "syn-carol", "SYN Carol",
                null, EnumSet.of(UserRole.HANDLER), CLOCK);
        UserProfile dave = UserProfile.newFor("https://sso.example.invalid", "sub-dave", "syn-dave", "SYN Dave",
                null, EnumSet.of(UserRole.HANDLER), CLOCK);
        Operative ownerless = owned.pseudonymize(CLOCK).reactivate(CLOCK);

        AssignOwnerView fresh = mapper.assignOwner(frame, ownerless, List.of(carol, dave), null, null, List.of(),
                null);
        AssignOwnerView again = mapper.assignOwner(frame, ownerless, List.of(carol, dave), dave.getId().toString(),
                "Own text", List.of("Owner: missing"), "Owner: missing");

        assertThat(fresh.action()).isEqualTo("/ctx/operative/" + ownerless.getId() + "/owner");
        assertThat(fresh.cancelUrl()).isEqualTo("/ctx/operative/" + ownerless.getId());
        assertThat(fresh.id()).isEqualTo(ownerless.getId().toString());
        assertThat(fresh.name()).isEqualTo(ownerless.getName());
        assertThat(fresh.historyEntry()).isEqualTo("Assigned operative to a new owner");
        assertThat(fresh.candidates()).extracting(Option::value, Option::label, Option::selected).containsExactly(
                org.assertj.core.groups.Tuple.tuple(carol.getId().toString(), "SYN Carol (syn-carol)", false),
                org.assertj.core.groups.Tuple.tuple(dave.getId().toString(), "SYN Dave (syn-dave)", false));
        assertThat(fresh.errors()).isEmpty();
        assertThat(fresh.ownerError()).isNull();
        assertThat(again.candidates()).extracting(Option::selected).containsExactly(false, true);
        assertThat(again.historyEntry()).isEqualTo("Own text");
        assertThat(again.ownerError()).isEqualTo("Owner: missing");
    }

    @Test
    void aFrozenOperativeOffersTheHistoryFormToAdminsJudgesAndOrgaOnly() {
        Operative frozen = owned.pseudonymize(CLOCK);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/operative/" + frozen.getId());
        Set<HistoryType> types = EnumSet.of(HistoryType.PUBLIC, HistoryType.PRIVATE);
        Page<de.paladinsinn.torg.dcis.domain.model.HistoryEntry> none = new Page<>(List.of(), 0, 10, 0);

        assertThat(mapper.history(request, frozen, HANDLER, null, false, none, types, null, List.of()).addTypes())
                .isEmpty();
        assertThat(mapper.history(request, frozen, ORGA, null, false, none, types, null, List.of()).addTypes())
                .hasSize(2);
        assertThat(mapper.history(request, owned, HANDLER, null, false, none, types, null, List.of()).addTypes())
                .hasSize(2);
    }

    @Test
    void theEditFormCarriesTheVersionHidden() {
        assertThat(mapper.form(frame, owned, null, ORGA, List.of()).version()).isEqualTo("6");
        assertThat(mapper.form(frame, owned.toBuilder().version(null).build(), null, ORGA, List.of()).version())
                .isNull();
        assertThat(mapper.form(frame, null, null, ORGA, List.of()).version()).isNull();
        OperativeFormInput submitted = new OperativeFormInput("Syn-Runner", "core-earth", null, null, null, "0", null,
                null, "5");
        assertThat(mapper.form(frame, owned, submitted, ORGA, List.of("e")).version()).isEqualTo("5");
    }
}
