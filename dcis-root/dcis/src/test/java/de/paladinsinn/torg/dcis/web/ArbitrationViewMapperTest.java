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
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationShown;
import de.paladinsinn.torg.dcis.application.port.in.InvalidArbitrationException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPolicy;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.ArbitrationDetailView;
import de.paladinsinn.torg.dcis.web.model.ArbitrationFormInput;
import de.paladinsinn.torg.dcis.web.model.ArbitrationFormView;
import de.paladinsinn.torg.dcis.web.model.ArbitrationListView;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Option;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The view models of the arbitration pages (ADR-060): the list with its filter, the actions per role, the names of
 * deactivated profiles, the start and edit forms, and the reading of the submitted forms. All data is synthetic.
 */
class ArbitrationViewMapperTest {
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
    private static final UUID ID = UUID.fromString("a4d00000-0000-4000-8000-000000000001");
    private static final UUID CLAIMANT = UUID.fromString("a4d00000-0000-4000-8000-0000000000c1");
    private static final UUID RESPONDENT = UUID.fromString("a4d00000-0000-4000-8000-0000000000c2");
    private static final UUID JUDGE = UUID.fromString("a4d00000-0000-4000-8000-0000000000d1");
    private static final UUID OTHER_JUDGE = UUID.fromString("a4d00000-0000-4000-8000-0000000000d2");
    private static final UUID SUBJECT = UUID.fromString("a4d00000-0000-4000-8000-0000000000e1");

    private final MessageLocalizer t = TestLocalizer.create();
    private final UserTime time = new UserTime(r -> BERLIN, new TorgI18nProperties(), CLOCK).withZone(BERLIN,
            Locale.UK);
    private final ArbitrationViewMapper mapper = new ArbitrationViewMapper(t, time);
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "syn-user", null, "/ctx/arbitrations", List.of());
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static Arbitration arbitration() {
        OffsetDateTime now = OffsetDateTime.now(CLOCK);
        return Arbitration.builder().id(ID).version(3).created(now).modified(now).name("SYN Arbitration")
                .subject(ArbitrationSubject.debrief(SUBJECT)).claim("Synthetic claim.").judge(JUDGE)
                .judgeName("SYN Judge").judgeAssignedAt(now).startedBy(CLAIMANT).startedByName("SYN Claimant")
                .party(ArbitrationParty.builder().profile(RESPONDENT).name(null)
                        .role(ArbitrationPartyRole.RESPONDENT).build())
                .party(ArbitrationParty.builder().profile(CLAIMANT).name("SYN Claimant")
                        .role(ArbitrationPartyRole.CLAIMANT).build())
                .block(ArbitrationBlock.of(RESPONDENT, CLAIMANT, JUDGE))
                .build();
    }

    private static OperativeCaller caller(final UUID profile, final String... roles) {
        return new OperativeCaller("syn-user", Set.of(roles), profile);
    }

    private static UserProfile judgeProfile(final UUID id, final String name) {
        return UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-" + id, "u-" + id, name, null,
                Set.of(UserRole.JUDGE), CLOCK).toBuilder().id(id).build();
    }

    @Test
    void theListKeepsTheFilterInItsLinksAndShowsTheStatus() {
        Arbitration active = arbitration();
        Arbitration concluded = arbitration().toBuilder().id(UUID.randomUUID()).judgment("Decided.").judge(null)
                .build();
        Arbitration deleted = arbitration().toBuilder().id(UUID.randomUUID()).judgeName(null)
                .deleted(OffsetDateTime.now(CLOCK)).build();

        ArbitrationListView view = mapper.list(frame, new ArbitrationFilter(true, true), true,
                new Page<>(List.of(active, concluded, deleted), 1, 12, 30), caller(JUDGE, "JUDGE"));

        assertThat(view.paging().previousUrl())
                .isEqualTo("/ctx/arbitrations?includeConcluded=true&includeDeleted=true&view=tiles&page=1");
        assertThat(view.listUrl()).isEqualTo("/ctx/arbitrations?includeConcluded=true&includeDeleted=true&page=1");
        assertThat(view.action()).isEqualTo("/ctx/arbitrations");
        assertThat(view.mayIncludeDeleted()).isTrue();
        assertThat(view.rows()).extracting("status").containsExactly("Active", "Concluded", "Deleted");
        assertThat(view.rows()).extracting("statusCss")
                .containsExactly("text-bg-primary", "text-bg-success", "text-bg-secondary");
        assertThat(view.rows()).extracting("judge")
                .containsExactly("SYN Judge", "No judge assigned", "Deactivated user profile");
        assertThat(view.rows().get(0).subject()).isEqualTo("Debrief");
        assertThat(view.rows().get(0).url()).isEqualTo("/ctx/arbitrations/" + ID);
        assertThat(view.rows().get(0).created()).contains("2026");

        ArbitrationListView plain = mapper.list(frame, ArbitrationFilter.active(), false,
                new Page<>(List.of(), 0, 12, 0), caller(CLAIMANT, "HANDLER"));
        assertThat(plain.tilesUrl()).isEqualTo("/ctx/arbitrations?view=tiles&page=1");
        assertThat(plain.mayIncludeDeleted()).isFalse();
    }

    @Test
    void anAdminGetsEveryActionOfAnActiveArbitration() {
        ArbitrationDetailView view = mapper.detail(frame, arbitration(), caller(UUID.randomUUID(), "ADMIN"),
                List.of(judgeProfile(JUDGE, "SYN Judge"), judgeProfile(OTHER_JUDGE, "SYN Other")),
                subject -> true, null, List.of());

        assertThat(view.actions().editUrl()).isEqualTo("/ctx/arbitrations/" + ID + "/edit");
        assertThat(view.actions().concludeUrl()).isEqualTo("/ctx/arbitrations/" + ID + "/conclude");
        assertThat(view.actions().deleteUrl()).isEqualTo("/ctx/arbitrations/" + ID + "/delete");
        assertThat(view.actions().restoreUrl()).isNull();
        assertThat(view.actions().judgeUrl()).isEqualTo("/ctx/arbitrations/" + ID + "/judge");
        assertThat(view.actions().blockUrl()).isEqualTo("/ctx/arbitrations/" + ID + "/blocklist");
        assertThat(view.actions().unblockUrl()).isEqualTo("/ctx/arbitrations/" + ID + "/blocklist/remove");
        assertThat(view.actions().historyUrl()).isEqualTo("/ctx/arbitrations/" + ID + "/history");
        assertThat(view.actions().challengeUrl()).isEqualTo("/ctx/arbitrations/new?type=JUDGE&id=" + ID);
        assertThat(view.judgeOptions()).extracting(Option::selected).containsExactly(true, false);
        assertThat(view.partyOptions()).extracting(Option::value)
                .containsExactly(CLAIMANT.toString(), RESPONDENT.toString());
        assertThat(view.parties()).extracting("name").containsExactly("SYN Claimant", "Deactivated user profile");
        assertThat(view.parties()).extracting("role").containsExactly("Claimant", "Respondent");
        assertThat(view.blocklist()).hasSize(1);
        assertThat(view.blocklist().get(0).removable()).isTrue();
        assertThat(view.blocklist().get(0).startUrl()).startsWith("/ctx/arbitrations/new?type=BLOCKLIST_ENTRY&id="
                + ID + "&first=");
        assertThat(view.subjectUrl()).isEqualTo("/ctx/debriefs/" + SUBJECT);
        assertThat(view.startedBy()).isEqualTo("SYN Claimant");
        assertThat(view.isDeleted()).isFalse();
        assertThat(view.isConcluded()).isFalse();
        assertThat(view.judgmentInput()).isEmpty();
        assertThat(view.judgmentInvalid()).isFalse();
    }

    @Test
    void aPartyReadsOnlyAndMayChallengeTheJudge() {
        ArbitrationDetailView view = mapper.detail(frame, arbitration(), caller(CLAIMANT, "HANDLER"), List.of(),
                subject -> subject.type() == ArbitrationSubjectType.JUDGE, null, null);

        assertThat(view.actions().editUrl()).isNull();
        assertThat(view.actions().concludeUrl()).isNull();
        assertThat(view.actions().deleteUrl()).isNull();
        assertThat(view.actions().judgeUrl()).isNull();
        assertThat(view.actions().blockUrl()).isNull();
        assertThat(view.actions().challengeUrl()).isNotNull();
        assertThat(view.blocklist().get(0).removable()).isFalse();
        assertThat(view.blocklist().get(0).startUrl()).isNull();
        assertThat(view.judgeOptions()).isEmpty();
        assertThat(view.partyOptions()).isEmpty();
        assertThat(view.errors()).isEmpty();
    }

    @Test
    void aJudgeWhoIsAPartyNeverChangesTheBlocklistButThePrecedingJudgeEdits() {
        Arbitration conflicted = arbitration().toBuilder()
                .party(ArbitrationParty.of(OTHER_JUDGE, ArbitrationPartyRole.WITNESS)).build();
        ArbitrationDetailView party = mapper.detail(frame, conflicted, caller(OTHER_JUDGE, "JUDGE"), List.of(),
                subject -> false, null, List.of());
        ArbitrationDetailView preceding = mapper.detail(frame, arbitration(), caller(JUDGE, "JUDGE"), List.of(),
                subject -> false, "Draft", List.of("An error"));

        assertThat(party.actions().blockUrl()).isNull();
        assertThat(party.actions().editUrl()).isNull();
        assertThat(party.actions().challengeUrl()).isNull();
        assertThat(preceding.actions().blockUrl()).isNotNull();
        assertThat(preceding.actions().editUrl()).isNotNull();
        assertThat(preceding.actions().deleteUrl()).isNull();
        assertThat(preceding.actions().judgeUrl()).isNull();
        assertThat(preceding.judgmentInput()).isEqualTo("Draft");
        assertThat(preceding.judgmentInvalid()).isTrue();
    }

    @Test
    void aDeletedArbitrationOffersOnlyTheRestorationAndAConcludedOneNoAssignment() {
        Arbitration deleted = arbitration().toBuilder().deleted(OffsetDateTime.now(CLOCK)).build();
        Arbitration concluded = arbitration().toBuilder().judgment("Decided.").judge(null).startedByName(null)
                .subject(ArbitrationSubject.report(SUBJECT)).build();

        ArbitrationDetailView deletedView = mapper.detail(frame, deleted, caller(JUDGE, "JUDGE"), List.of(),
                subject -> true, null, List.of());
        ArbitrationDetailView concludedView = mapper.detail(frame, concluded, caller(UUID.randomUUID(), "ADMIN"),
                List.of(judgeProfile(JUDGE, "SYN Judge")), subject -> true, null, List.of());

        assertThat(deletedView.actions().restoreUrl()).isEqualTo("/ctx/arbitrations/" + ID + "/restore");
        assertThat(deletedView.actions().editUrl()).isNull();
        assertThat(deletedView.actions().blockUrl()).isNull();
        assertThat(deletedView.actions().challengeUrl()).isNull();
        assertThat(deletedView.blocklist().get(0).startUrl()).isNull();
        assertThat(deletedView.isDeleted()).isTrue();
        assertThat(deletedView.deleted()).isNotBlank();
        assertThat(concludedView.actions().judgeUrl()).isNull();
        assertThat(concludedView.judgeOptions()).isEmpty();
        // Without a judge, nobody can challenge one.
        assertThat(concludedView.actions().challengeUrl()).isNull();
        assertThat(concludedView.judgment()).isEqualTo("Decided.");
        assertThat(concludedView.judgmentInput()).isEqualTo("Decided.");
        assertThat(concludedView.isConcluded()).isTrue();
        assertThat(concludedView.subjectUrl()).isEqualTo("/ctx/reports/" + SUBJECT);
        assertThat(concludedView.subject()).isEqualTo("Report");
        assertThat(concludedView.startedBy()).isEqualTo("Deactivated user profile");
    }

    @Test
    void theStartFormNamesTheSubjectAndKeepsTheInputAfterARejection() {
        ArbitrationSubject entry = ArbitrationSubject.blocklistEntry(ID, CLAIMANT, RESPONDENT);
        InvalidArbitrationException invalid = new InvalidArbitrationException(List.of(
                Violation.of("name", Violation.REQUIRED), Violation.of("parties[" + CLAIMANT + "].role",
                        Violation.REQUIRED), new Violation(null, Violation.REQUIRED, List.of())));
        ArbitrationFormInput input = new ArbitrationFormInput(null, null, "Claim", "Entry", "BLOCKLIST_ENTRY",
                ID.toString(), CLAIMANT.toString(), RESPONDENT.toString(), null, null, null, null);

        ArbitrationFormView empty = mapper.startForm(frame, ArbitrationSubject.judge(ID), null, null);
        ArbitrationFormView rejected = mapper.startForm(frame, entry, input, invalid);

        assertThat(empty.editing()).isFalse();
        assertThat(empty.action()).isEqualTo("/ctx/arbitrations/new");
        assertThat(empty.cancelUrl()).isEqualTo("/ctx/arbitrations/" + ID);
        assertThat(empty.subject()).isEqualTo("Preceding judge of an arbitration");
        assertThat(empty.subjectType()).isEqualTo("JUDGE");
        assertThat(empty.first()).isNull();
        assertThat(empty.name()).isEmpty();
        assertThat(empty.errors()).isEmpty();
        assertThat(empty.isInvalid("name")).isFalse();
        assertThat(rejected.first()).isEqualTo(CLAIMANT.toString());
        assertThat(rejected.second()).isEqualTo(RESPONDENT.toString());
        assertThat(rejected.subject()).isEqualTo("Entry of an arbitration-blocklist");
        assertThat(rejected.name()).isEmpty();
        assertThat(rejected.claim()).isEqualTo("Claim");
        assertThat(rejected.historyEntry()).isEqualTo("Entry");
        assertThat(rejected.errors()).hasSize(3).first().asString().contains("Name");
        assertThat(rejected.isInvalid("name")).isTrue();
        assertThat(rejected.isInvalid("parties")).isTrue();
        assertThat(rejected.isInvalid("claim")).isFalse();
    }

    @Test
    void theEditFormOffersTheRolesAndTheCandidatesThatAreNoPartyNorJudge() {
        UserProfile newcomer = judgeProfile(OTHER_JUDGE, "SYN Newcomer");
        List<UserProfile> candidates = List.of(judgeProfile(JUDGE, "SYN Judge"), newcomer,
                judgeProfile(CLAIMANT, "SYN Claimant"));

        ArbitrationFormView form = mapper.editForm(frame, arbitration(), candidates, null, null);

        assertThat(form.editing()).isTrue();
        assertThat(form.action()).isEqualTo("/ctx/arbitrations/" + ID + "/edit");
        assertThat(form.cancelUrl()).isEqualTo("/ctx/arbitrations/" + ID);
        assertThat(form.historyUrl()).isEqualTo("/ctx/arbitrations/" + ID + "/history");
        assertThat(form.name()).isEqualTo("SYN Arbitration");
        assertThat(form.claim()).isEqualTo("Synthetic claim.");
        assertThat(form.historyEntry()).isEmpty();
        assertThat(form.parties()).extracting("name").containsExactly("SYN Claimant", "Deactivated user profile");
        assertThat(form.parties().get(0).roles()).hasSize(ArbitrationPartyRole.values().length + 1);
        assertThat(form.parties().get(0).roles().get(0).value()).isEmpty();
        assertThat(form.parties().get(0).roles()).filteredOn(Option::selected).extracting(Option::value)
                .containsExactly("CLAIMANT");
        assertThat(form.candidates()).extracting(Option::value).containsExactly("", OTHER_JUDGE.toString());
        assertThat(form.roles()).hasSize(ArbitrationPartyRole.values().length);
        assertThat(form.roles()).filteredOn(Option::selected).extracting(Option::value).containsExactly("WITNESS");
    }

    @Test
    void theEditFormShowsTheSubmittedPartiesWithTheJudgmentTheFormShowed() {
        ArbitrationFormInput input = new ArbitrationFormInput(null, " Changed ", " New claim ", "Why",
                null, null, null, null, List.of(CLAIMANT.toString(), RESPONDENT.toString(), "no-uuid"),
                List.of("WITNESS", "", "OTHER"), OTHER_JUDGE.toString(), "nonsense");

        ArbitrationFormView form = mapper.editForm(frame, arbitration(), List.of(judgeProfile(OTHER_JUDGE,
                "SYN Newcomer")), input, null);

        assertThat(form.name()).isEqualTo(" Changed ");
        assertThat(form.historyEntry()).isEqualTo("Why");
        assertThat(form.parties()).extracting("name").containsExactly("SYN Claimant", "SYN Newcomer");
        assertThat(form.parties()).extracting("role").containsExactly("Witness", "No role");
    }

    @Test
    void theChangesTakeNameClaimAndParties() {
        ArbitrationFormInput input = new ArbitrationFormInput(null, " Changed ", " New claim ", null, null, null,
                null, null, List.of(CLAIMANT.toString(), RESPONDENT.toString()), List.of("claimant"),
                RESPONDENT.toString(), "EXPERT");

        Arbitration changes = ArbitrationViewMapper.changes(input, arbitration());
        Arbitration noParties = ArbitrationViewMapper.changes(new ArbitrationFormInput(null, null, null, null,
                null, null, null, null, null, null, " ", null), arbitration());

        ArbitrationShown shown = ArbitrationViewMapper.shown(input);
        assertThat(shown.parties()).containsExactlyInAnyOrder(CLAIMANT, RESPONDENT);
        assertThat(shown.judgment()).isNull();
        assertThat(changes.getName()).isEqualTo("Changed");
        assertThat(changes.getClaim()).isEqualTo("New claim");
        assertThat(changes.getParties()).extracting(ArbitrationParty::getProfile, ArbitrationParty::getRole)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(CLAIMANT, ArbitrationPartyRole.CLAIMANT),
                        org.assertj.core.groups.Tuple.tuple(RESPONDENT, ArbitrationPartyRole.EXPERT));
        assertThat(noParties.getParties()).isEmpty();
        assertThat(noParties.getName()).isNull();
    }

    @Test
    void theSubjectOfTheStartFormMustBeCompleteAndWellFormed() {
        assertThat(ArbitrationViewMapper.subjectOf("debrief", SUBJECT.toString(), null, null))
                .contains(ArbitrationSubject.debrief(SUBJECT));
        assertThat(ArbitrationViewMapper.subjectOf("REPORT", SUBJECT.toString(), CLAIMANT.toString(), null))
                .contains(ArbitrationSubject.report(SUBJECT));
        assertThat(ArbitrationViewMapper.subjectOf("BLOCKLIST_ENTRY", ID.toString(), CLAIMANT.toString(),
                RESPONDENT.toString())).contains(ArbitrationSubject.blocklistEntry(ID, CLAIMANT, RESPONDENT));
        assertThat(ArbitrationViewMapper.subjectOf("BLOCKLIST_ENTRY", ID.toString(), CLAIMANT.toString(), "x"))
                .isEmpty();
        assertThat(ArbitrationViewMapper.subjectOf("nonsense", ID.toString(), null, null)).isEmpty();
        assertThat(ArbitrationViewMapper.subjectOf("JUDGE", "no-uuid", null, null)).isEmpty();
        assertThat(ArbitrationViewMapper.subjectOf(null, null, null, null)).isEmpty();
        assertThat(ArbitrationViewMapper.uuid(" " + ID + " ")).contains(ID);
        assertThat(ArbitrationViewMapper.uuid(" ")).isEmpty();
        assertThat(ArbitrationViewMapper.uuid(null)).isEmpty();
    }

    @Test
    void theDraftTakesNameClaimAndSubject() {
        Arbitration draft = ArbitrationViewMapper.draft(new ArbitrationFormInput(null, " Name ", " Claim ", null,
                null, null, null, null, null, null, null, null), ArbitrationSubject.report(SUBJECT));

        assertThat(draft.getName()).isEqualTo("Name");
        assertThat(draft.getClaim()).isEqualTo("Claim");
        assertThat(draft.getSubject()).isEqualTo(ArbitrationSubject.report(SUBJECT));
        assertThat(mapper.errors(null)).isEmpty();
        assertThat(mapper.errors(new InvalidArbitrationException(List.of(Violation.of("judge",
                ArbitrationPolicy.NOT_A_JUDGE))))).containsExactly("Preceding judge: the user is no active judge.");
    }

    @Test
    void everySubjectTypeAndRoleHasAText() {
        for (ArbitrationSubjectType type : ArbitrationSubjectType.values()) {
            ArbitrationSubject subject = type == ArbitrationSubjectType.BLOCKLIST_ENTRY
                    ? ArbitrationSubject.blocklistEntry(ID, CLAIMANT, RESPONDENT)
                    : new ArbitrationSubject(type, ID, null, null);
            assertThat(mapper.startForm(frame, subject, null, null).subject()).doesNotStartWith("arbitration.");
        }
        assertThat(Arrays.stream(ArbitrationPartyRole.values())
                .map(role -> t.text("arbitration.role." + role.name().toLowerCase(Locale.ROOT))))
                .noneMatch(text -> text.startsWith("arbitration."));
    }

    @Test
    void aBlankNameOfTheStarterIsShownLikeAMissingOne() {
        ArbitrationDetailView view = mapper.detail(frame, arbitration().toBuilder().startedByName("  ").build(),
                caller(CLAIMANT, "HANDLER"), List.of(), subject -> false, null, null);

        assertThat(view.startedBy()).isEqualTo("Deactivated user profile");
    }

    @Test
    void theJudgmentInputIsMarkedInvalidOnlyWithErrors() {
        Arbitration stored = arbitration();
        ArbitrationDetailView none = mapper.detail(frame, stored, caller(CLAIMANT, "HANDLER"), List.of(),
                subject -> false, "Typed", null);
        ArbitrationDetailView empty = mapper.detail(frame, stored, caller(CLAIMANT, "HANDLER"), List.of(),
                subject -> false, "Typed", List.of());
        ArbitrationDetailView rejected = mapper.detail(frame, stored, caller(CLAIMANT, "HANDLER"), List.of(),
                subject -> false, "Typed", List.of("error"));

        assertThat(none.judgmentInput()).isEqualTo("Typed");
        assertThat(none.judgmentInvalid()).isFalse();
        assertThat(empty.judgmentInvalid()).isFalse();
        assertThat(rejected.judgmentInvalid()).isTrue();
    }

    @Test
    void theErrorsNameTheInputsOfTheForms() {
        var invalid = new InvalidArbitrationException(List.of(
                Violation.of("parties", Violation.REQUIRED), Violation.of("parties[" + CLAIMANT + "].role",
                        Violation.REQUIRED), Violation.of("judge", Violation.REQUIRED),
                Violation.of("blocklist", Violation.REQUIRED), Violation.of("subject", Violation.REQUIRED)));

        // The judge and the blocklist have inputs on the detail page only, so the edit form names no field for them.
        assertThat(mapper.fieldErrors(invalid).links().values()).containsExactlyInAnyOrder("arb-parties",
                "arb-party-" + CLAIMANT);
        assertThat(mapper.detailFieldErrors(invalid).links().values()).containsExactlyInAnyOrder("arb-judge-select",
                "arb-block-second");
    }
}
