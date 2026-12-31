/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.event.BriefingEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.DebriefEvent;
import de.paladinsinn.torg.dcis.domain.event.DecisionPointEvent;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.FactionEvent;
import de.paladinsinn.torg.dcis.domain.event.FactionXpEvent;
import de.paladinsinn.torg.dcis.domain.event.HistoryEntryAdded;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import de.paladinsinn.torg.dcis.domain.event.MissionEvent;
import de.paladinsinn.torg.dcis.domain.event.NoteToOperativesEvent;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.event.ReportEvent;
import de.paladinsinn.torg.dcis.domain.event.UserProfileDataEvent;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The toasts about the domain events of the DCIS, for the user who acted (ADR-024). */
class ActionToastListenerTest {
    private static final UUID ACTOR = UUID.fromString("0a000000-0000-4000-8000-00000000000a");
    private static final UUID OBJECT = UUID.fromString("0a000000-0000-4000-8000-00000000000b");

    private final List<Object> published = new ArrayList<>();
    private final ActionToastListener listener = new ActionToastListener(published::add);

    @BeforeEach
    void signIn() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("user", "x",
                List.of(new UserProfileAuthority(ACTOR))));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    private static HistoryEvent event(final String type, final String key, final UUID actor) {
        EventHistory history = key == null ? EventHistory.of(actor, null) : EventHistory.of(actor, "own text",
                EventHistoryEntry.of(HistoryOwnerType.MISSION, OBJECT, HistoryType.PUBLIC, key, true));
        DcisChange change = DcisChange.UPDATED;
        return switch (type) {
            case "operative" -> new OperativeEvent(change, mock(Operative.class), history);
            case "mission" -> new MissionEvent(change, mock(Mission.class), history);
            case "briefing" -> new BriefingEvent(change, mock(Briefing.class), history);
            case "debrief" -> new DebriefEvent(change, mock(Debrief.class), history);
            case "report" -> new ReportEvent(change, mock(Report.class), history);
            case "note" -> new NoteToOperativesEvent(change, mock(NoteToOperatives.class), history);
            case "point" -> new DecisionPointEvent(change, mock(DecisionPoint.class), history);
            case "rating" -> new DecisionPointEvent(DcisChange.RATED, mock(DecisionPoint.class), history);
            case "faction" -> new FactionEvent(change, mock(Faction.class), history);
            case "xp" -> new FactionXpEvent(change, mock(FactionXp.class), history);
            case "arbitration" -> new ArbitrationEvent(change, mock(Arbitration.class), history);
            default -> new UserProfileDataEvent(change, mock(UserProfile.class), history);
        };
    }

    @ParameterizedTest
    @CsvSource({
            "operative, CREATED, operative-saved", "operative, MODIFIED, operative-saved",
            "operative, RETIRED, operative-retired", "operative, RESTORED, operative-reactivated",
            "operative, DELETED, operative-pseudonymized", "operative, OWNER_ASSIGNED, operative-owner-assigned",
            "mission, CREATED, mission-saved", "mission, DELETED, mission-deleted", "mission, RESTORED, mission-restored",
            "briefing, MODIFIED, briefing-saved", "briefing, DELETED, briefing-deleted",
            "briefing, RESTORED, briefing-restored", "briefing, REGISTERED, operative-registered",
            "briefing, ADDED, operative-added", "briefing, APPROVED, registration-approved",
            "briefing, CONFIRMED, operative-confirmed", "briefing, DECLINED, registration-declined",
            "briefing, UNREGISTERED, operative-unregistered",
            "debrief, CREATED, debrief-saved", "debrief, DELETED, debrief-deleted", "debrief, RESTORED, debrief-restored",
            "report, MODIFIED, report-saved", "report, DELETED, report-deleted", "report, RESTORED, report-restored",
            "report, DEBRIEFED, operative-debrief-saved", "note, CREATED, note-saved", "note, DELETED, note-deleted",
            "note, RESTORED, note-restored", "point, CREATED, decision-point-saved",
            "point, DELETED, decision-point-deleted", "point, RESTORED, decision-point-restored",
            "faction, MODIFIED, faction-saved", "faction, DELETED, faction-deleted",
            "arbitration, CREATED, arbitration-saved", "arbitration, DELETED, arbitration-deleted",
            "arbitration, RESTORED, arbitration-restored", "arbitration, CONCLUDED, arbitration-concluded",
            "arbitration, JUDGE_ASSIGNED, arbitration-judge-assigned",
            "arbitration, BLOCK_ADDED, arbitration-blocklist-saved",
            "arbitration, BLOCK_REMOVED, arbitration-blocklist-saved", "profile, MODIFIED, blacklist-saved"
    })
    void theTypeOfTheEventAndTheActionNameTheCode(final String type, final HistoryAction action, final String code)
            throws IOException {
        listener.on(event(type, action.key(), ACTOR));

        assertThat(published).containsExactly(UserToastRequested.of(UserToastRequested.Severity.SUCCESS, code));
        assertTranslated(code);
    }

    @ParameterizedTest
    @CsvSource({"rating, history.decision-point.rated, decision-point-rated",
            "xp, history.faction.xp-changed, faction-xp-saved",
            "profile, history.profile.commander_factions_changed, commander-factions-saved"})
    void anEventWithAHistoryTextOfItsOwnHasItsCodeToo(final String type, final String key, final String code)
            throws IOException {
        listener.on(event(type, key, ACTOR));

        assertThat(published).containsExactly(UserToastRequested.of(UserToastRequested.Severity.SUCCESS, code));
        assertTranslated(code);
    }

    @ParameterizedTest
    @CsvSource({"arbitration, history.default.judge_removed", "arbitration, history.default.judge_missing",
            "mission, history.default.registered", "mission, history.unknown", "briefing,"})
    void aConsequenceOfAnotherChangeShowsNothing(final String type, final String key) {
        listener.on(event(type, key, ACTOR));

        assertThat(published).isEmpty();
    }

    @Test
    void theBookingOfARatingShowsNoToastOfItsOwn() {
        listener.on(new FactionXpEvent(DcisChange.BOOKED, mock(FactionXp.class), EventHistory.of(ACTOR, null)));

        assertThat(published).isEmpty();
    }

    @Test
    void aManualHistoryEntryShowsItsToast() throws IOException {
        listener.on(new HistoryEntryAdded(HistoryOwnerType.MISSION, OBJECT, ACTOR));

        assertThat(published).containsExactly(UserToastRequested.of(UserToastRequested.Severity.SUCCESS, "history-entry-added"));
        assertTranslated("history-entry-added");
    }

    @Test
    void aChangeOfTheSystemOrOfAnotherUserShowsNothing() {
        listener.on(event("arbitration", HistoryAction.JUDGE_ASSIGNED.key(), null));
        listener.on(event("mission", HistoryAction.MODIFIED.key(), OBJECT));
        listener.on(new HistoryEntryAdded(HistoryOwnerType.MISSION, OBJECT, OBJECT));

        assertThat(published).isEmpty();
    }

    @Test
    void anEventOfAnUnknownTypeShowsNothing() {
        HistoryEvent unknown = mock(HistoryEvent.class);
        when(unknown.history()).thenReturn(EventHistory.of(ACTOR, null));

        listener.on(unknown);

        assertThat(published).isEmpty();
    }

    private static void assertTranslated(final String code) throws IOException {
        for (String bundle : List.of("messages", "messages_de", "messages_fr", "messages_es")) {
            Properties texts = new Properties();
            try (var reader = new InputStreamReader(ActionToastListenerTest.class
                    .getResourceAsStream("/i18n/" + bundle + ".properties"), StandardCharsets.UTF_8)) {
                texts.load(reader);
            }
            assertThat(texts.getProperty("notice." + code)).as(bundle + ": " + code).endsWith(".");
        }
    }
}
