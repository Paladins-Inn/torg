/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.InvalidArbitrationException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.ArbitrationFormInput;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.CsrfViewModel;
import de.paladinsinn.torg.dcis.web.model.Frame;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The templates of the arbitration pages (ADR-060) with the real view mapper: the list as table and tiles, the detail
 * page per role and state, and the start and edit forms with their accessibility marks. All data is synthetic.
 */
class ArbitrationTemplatesTest {
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
    private static final UUID ID = UUID.fromString("a4d00000-0000-4000-8000-000000000041");
    private static final UUID CLAIMANT = UUID.fromString("a4d00000-0000-4000-8000-0000000000a1");
    private static final UUID RESPONDENT = UUID.fromString("a4d00000-0000-4000-8000-0000000000a2");
    private static final UUID JUDGE = UUID.fromString("a4d00000-0000-4000-8000-0000000000a3");

    private final TemplateEngine engine = TemplateEngine.createPrecompiled(ContentType.Html);
    private final MessageLocalizer t = TestLocalizer.create();
    private final ArbitrationViewMapper mapper = new ArbitrationViewMapper(t,
            new UserTime(r -> BERLIN, new TorgI18nProperties(), CLOCK).withZone(BERLIN, Locale.UK));

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    private Frame frame(final boolean csrf) {
        return new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "syn", csrf ? new CsrfViewModel("_csrf", "X-CSRF-TOKEN", "token-1") : null, "/ctx/arbitrations",
                List.of());
    }

    private String render(final String template, final Object view) {
        StringOutput output = new StringOutput();
        engine.render(template, Map.<String, Object>of("view", view), output);
        return output.toString();
    }

    private static Arbitration arbitration() {
        OffsetDateTime now = OffsetDateTime.now(CLOCK);
        return Arbitration.builder().id(ID).version(2).created(now).modified(now).name("SYN <Arbitration>")
                .subject(ArbitrationSubject.debrief(UUID.randomUUID())).claim("Synthetic <b>claim</b>.")
                .judge(JUDGE).judgeName("SYN Judge").startedBy(CLAIMANT).startedByName("SYN Claimant")
                .party(ArbitrationParty.builder().profile(CLAIMANT).name("SYN Claimant")
                        .role(ArbitrationPartyRole.CLAIMANT).build())
                .party(ArbitrationParty.builder().profile(RESPONDENT).name("SYN Respondent")
                        .role(ArbitrationPartyRole.RESPONDENT).build())
                .block(ArbitrationBlock.of(CLAIMANT, RESPONDENT, JUDGE))
                .build();
    }

    private static OperativeCaller caller(final UUID profile, final String... roles) {
        return new OperativeCaller("syn", Set.of(roles), profile);
    }

    @Test
    void theListShowsATableTilesOrAnEmptyHint() {
        Page<Arbitration> page = new Page<>(List.of(arbitration()), 0, 12, 1);
        String table = render("dcis/pages/arbitrationList.jte", mapper.list(frame(true),
                new ArbitrationFilter(true, false), false, page, caller(JUDGE, "JUDGE")));
        String tiles = render("dcis/fragments/arbitrationResults.jte", mapper.list(frame(true),
                ArbitrationFilter.active(), true, page, caller(CLAIMANT, "HANDLER")));
        String empty = render("dcis/pages/arbitrationList.jte", mapper.list(frame(false),
                ArbitrationFilter.active(), true, new Page<>(List.of(), 0, 12, 0), caller(CLAIMANT, "HANDLER")));

        assertThat(table).contains("id=\"arb-deleted\"").contains("id=\"arb-concluded\"")
                .contains("SYN &lt;Arbitration&gt;").contains("data-announce=\"1 arbitrations found\"")
                .contains("<table");
        assertThat(tiles).contains("dcis-arbitration-tile").contains("Judge: SYN Judge").doesNotContain("<table");
        assertThat(empty).doesNotContain("id=\"arb-deleted\"").contains("There are no arbitrations")
                .contains("name=\"view\" value=\"tiles\"");
    }

    @Test
    void anAdminSeesEveryFormOfAnActiveArbitration() {
        UserProfile judge = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-j", "u-j", "SYN Judge",
                null, Set.of(UserRole.JUDGE), CLOCK).toBuilder().id(JUDGE).build();
        String html = render("dcis/pages/arbitrationDetail.jte", mapper.detail(frame(true), arbitration(),
                caller(UUID.randomUUID(), "ADMIN"), List.of(judge), subject -> true, null, List.of()));

        assertThat(html).contains("SYN &lt;Arbitration&gt;").contains("Synthetic &lt;b&gt;claim&lt;/b&gt;.")
                .contains("action=\"/ctx/arbitrations/" + ID + "/judge\"")
                .contains("action=\"/ctx/arbitrations/" + ID + "/conclude\"")
                .contains("action=\"/ctx/arbitrations/" + ID + "/blocklist\"")
                .contains("action=\"/ctx/arbitrations/" + ID + "/blocklist/remove\"")
                .contains("href=\"/ctx/arbitrations/" + ID + "/edit\"")
                .contains("id=\"dcis-delete-modal\"")
                .contains("data-dcis-arbitration-start=\"judge\"")
                .contains("data-dcis-arbitration-start=\"blocklist-entry\"")
                .contains("name=\"_csrf\" value=\"token-1\"")
                .contains("aria-invalid=\"false\"")
                .contains("hx-get=\"/ctx/arbitrations/" + ID + "/history\"")
                .contains("SYN Claimant and SYN Respondent");
    }

    @Test
    void aPartyReadsTheConcludedArbitrationWithoutForms() {
        Arbitration concluded = arbitration().toBuilder().judgment("Decided <i>so</i>.").clearBlocklist().build();
        String html = render("dcis/pages/arbitrationDetail.jte", mapper.detail(frame(false), concluded,
                caller(CLAIMANT, "HANDLER"), List.of(), subject -> false, null, List.of("An error")));

        assertThat(html).contains("Decided &lt;i&gt;so&lt;/i&gt;.").contains("id=\"arb-judgment-text\"")
                .contains("The arbitration-blocklist is empty.").contains("An error")
                .doesNotContain("/conclude\"").doesNotContain("/judge\"").doesNotContain("dcis-delete-modal")
                .doesNotContain("data-dcis-arbitration-start").doesNotContain("/edit\"");
    }

    @Test
    void aDeletedArbitrationOffersTheRestorationAndARejectedJudgmentIsMarked() {
        Arbitration deleted = arbitration().toBuilder().deleted(OffsetDateTime.now(CLOCK)).clearParties().build();
        String restore = render("dcis/pages/arbitrationDetail.jte", mapper.detail(frame(true), deleted,
                caller(JUDGE, "JUDGE"), List.of(), subject -> true, null, List.of()));
        String rejected = render("dcis/pages/arbitrationDetail.jte", mapper.detail(frame(false), arbitration(),
                caller(JUDGE, "JUDGE"), List.of(), subject -> false, "", List.of("Judgment is required.")));
        String noJudges = render("dcis/pages/arbitrationDetail.jte", mapper.detail(frame(false), arbitration(),
                caller(UUID.randomUUID(), "ADMIN"), List.of(), subject -> false, null, List.of()));

        assertThat(restore).contains("action=\"/ctx/arbitrations/" + ID + "/restore\"")
                .contains("The arbitration has no parties.").doesNotContain("/conclude\"");
        assertThat(rejected).contains("aria-invalid=\"true\"").contains("is-invalid");
        assertThat(noJudges).contains("There is no active judge.");
    }

    @Test
    void theStartAndEditFormsCarryTheirHiddenFieldsAndErrorMarks() {
        InvalidArbitrationException invalid = new InvalidArbitrationException(List.of(
                Violation.of("name", Violation.REQUIRED), Violation.of("claim", Violation.REQUIRED),
                Violation.of("parties", Violation.REQUIRED), Violation.of("historyEntry", Violation.REQUIRED)));
        String start = render("dcis/pages/arbitrationForm.jte", mapper.startForm(frame(true),
                ArbitrationSubject.blocklistEntry(ID, CLAIMANT, RESPONDENT), new ArbitrationFormInput(null, "N",
                        "C", null, null, null, null, null, null, null, null, null), invalid));
        String plainStart = render("dcis/pages/arbitrationForm.jte", mapper.startForm(frame(false),
                ArbitrationSubject.report(ID), null, null));
        String edit = render("dcis/pages/arbitrationForm.jte", mapper.editForm(frame(true), arbitration(),
                List.of(), null, null));

        assertThat(start).contains("name=\"type\" value=\"BLOCKLIST_ENTRY\"").contains("name=\"first\" value=\""
                + CLAIMANT + "\"").contains("id=\"arb-errors\"").contains("aria-invalid=\"true\"")
                .contains("Request arbitration").doesNotContain("name=\"version\"")
                .doesNotContain("dcis-history-modal");
        assertThat(plainStart).doesNotContain("name=\"first\"").doesNotContain("id=\"arb-errors\"")
                .contains("href=\"/ctx/reports/" + ID + "\"");
        assertThat(edit).doesNotContain("name=\"version\"").contains("name=\"shownJudgment\"").contains("name=\"partyRole\"")
                .contains("id=\"arb-new-party\"").contains("dcis-history-modal")
                .contains("name=\"party\" value=\"" + CLAIMANT + "\"");
    }
}
