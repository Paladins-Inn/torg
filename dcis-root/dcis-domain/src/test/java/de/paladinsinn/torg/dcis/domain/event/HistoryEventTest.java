/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The domain events with history (ADR-053, ADR-060) carry the change, the full state, and the history entries.
 */
class HistoryEventTest {
    private static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-0000000000b1");
    private static final UUID ACTOR = UUID.fromString("90000000-0000-4000-8000-0000000000b2");
    private static final EventHistoryEntry ENTRY = EventHistoryEntry.of(HistoryOwnerType.MISSION, OWNER,
            HistoryType.PUBLIC, "history.default.created", true, HistoryOwnerType.MISSION);
    private static final EventHistory HISTORY = EventHistory.of(ACTOR, "Synthetic text", ENTRY);

    @Test
    void theEntryCopiesItsArguments() {
        List<Object> arguments = new ArrayList<>(List.of("a"));
        EventHistoryEntry entry = new EventHistoryEntry(HistoryOwnerType.OPERATIVE, OWNER, HistoryType.PRIVATE,
                "key", arguments, false, false, false);
        arguments.add("b");

        assertThat(entry.arguments()).containsExactly("a");
        assertThatThrownBy(() -> entry.arguments().add("c")).isInstanceOf(UnsupportedOperationException.class);
        assertThat(ENTRY.replaceable()).isTrue();
        assertThat(ENTRY.arguments()).containsExactly(HistoryOwnerType.MISSION);
    }

    @Test
    void anEntryCanHaveNoCreator() {
        assertThat(ENTRY.withoutCreator()).isFalse();
        assertThat(ENTRY.anonymous().withoutCreator()).isTrue();
        assertThat(ENTRY.anonymous()).usingRecursiveComparison().ignoringFields("withoutCreator").isEqualTo(ENTRY);
    }

    @Test
    void aLegalEntryHasAFixedTextAndBelongsToADataObjectOfTheDcis() {
        EventHistoryEntry fixed = EventHistoryEntry.of(HistoryOwnerType.OPERATIVE, OWNER, HistoryType.PRIVATE, "key",
                false);

        assertThat(fixed.legal()).isFalse();
        assertThat(fixed.asLegal().legal()).isTrue();
        assertThat(fixed.asLegal()).usingRecursiveComparison().ignoringFields("legal").isEqualTo(fixed);
        assertThat(fixed.anonymous().asLegal()).isEqualTo(fixed.asLegal().anonymous());
        assertThatIllegalArgumentException().as("a text of the user").isThrownBy(ENTRY::asLegal);
        EventHistoryEntry ofProfile = EventHistoryEntry.of(HistoryOwnerType.USER_PROFILE, OWNER, HistoryType.PRIVATE,
                "key", false);
        assertThatIllegalArgumentException().isThrownBy(ofProfile::asLegal);
    }

    @Test
    void theEventOfAnAssignmentCarriesBothOwnersByTheirIds() {
        Operative operative = Operative.builder().id(OWNER).build();
        OperativeEvent assigned = new OperativeEvent(DcisChange.UPDATED, operative, HISTORY,
                new OperativeEvent.OwnerChange(null, ACTOR));

        assertThat(assigned.ownerChange().former()).as("nobody owned it").isNull();
        assertThat(assigned.ownerChange().owner()).isEqualTo(ACTOR);
        assertThat(new OperativeEvent(DcisChange.UPDATED, operative, HISTORY).ownerChange()).isNull();
        assertThatNullPointerException().isThrownBy(() -> new OperativeEvent.OwnerChange(OWNER, null));
    }

    @Test
    void theEntryNeedsItsOwnerVisibilityKeyAndArguments() {
        List<Executable> invalid = List.of(
                () -> EventHistoryEntry.of(null, OWNER, HistoryType.PUBLIC, "key", false),
                () -> EventHistoryEntry.of(HistoryOwnerType.MISSION, null, HistoryType.PUBLIC, "key", false),
                () -> EventHistoryEntry.of(HistoryOwnerType.MISSION, OWNER, null, "key", false),
                () -> EventHistoryEntry.of(HistoryOwnerType.MISSION, OWNER, HistoryType.PUBLIC, null, false),
                () -> new EventHistoryEntry(HistoryOwnerType.MISSION, OWNER, HistoryType.PUBLIC, "key", null, false,
                        false, false));
        invalid.forEach(call -> assertThatNullPointerException().isThrownBy(call::execute));
    }

    @Test
    void theHistoryCopiesItsEntriesAndAllowsTheOrganisation() {
        List<EventHistoryEntry> entries = new ArrayList<>(List.of(ENTRY));
        EventHistory history = new EventHistory(null, null, entries);
        entries.add(ENTRY);

        assertThat(history.entries()).containsExactly(ENTRY);
        assertThat(history.actor()).isNull();
        assertThat(HISTORY.actor()).isEqualTo(ACTOR);
        assertThat(HISTORY.text()).isEqualTo("Synthetic text");
        assertThatNullPointerException().isThrownBy(() -> new EventHistory(ACTOR, null, null));
    }

    @Test
    void everyAreaEventCarriesChangeStateAndHistory() {
        check(NoteToOperativesEvent::new, NoteToOperatives.builder().id(OWNER).build(), NoteToOperativesEvent::note);
        check(MissionEvent::new, Mission.builder().id(OWNER).build(), MissionEvent::mission);
        check(DecisionPointEvent::new, DecisionPoint.builder().id(OWNER).build(), DecisionPointEvent::point);
        check(CampaignEvent::new, Campaign.builder().id(OWNER).build(), CampaignEvent::campaign);
        check(BriefingEvent::new, Briefing.builder().id(OWNER).build(), BriefingEvent::briefing);
        check(DebriefEvent::new, Debrief.builder().id(OWNER).build(), DebriefEvent::debrief);
        check(ReportEvent::new, Report.builder().id(OWNER).build(), ReportEvent::report);
        check(ArbitrationEvent::new, Arbitration.builder().id(OWNER).build(), ArbitrationEvent::arbitration);
        check(OperativeEvent::new, Operative.builder().id(OWNER).build(), OperativeEvent::operative);
        check(FactionEvent::new, Faction.builder().id(OWNER).build(), FactionEvent::faction);
        check(FactionXpEvent::new, FactionXp.empty(OWNER, "syn-faction"), FactionXpEvent::account);
    }

    @Test
    void theEventOfTheDcisDataOfAUserProfileCarriesChangeStateAndHistory() {
        check(UserProfileDataEvent::new, UserProfile.builder().id(OWNER).build(), UserProfileDataEvent::profile);
    }

    @Test
    void theTextOfAnEntryHasAMaximumLength() {
        assertThat(HistoryEntry.violationsOf("historyEntry", null)).isEmpty();
        assertThat(HistoryEntry.violationsOf("historyEntry", " " + "x".repeat(HistoryEntry.MAX_DATA_LENGTH) + " "))
                .isEmpty();
        assertThat(HistoryEntry.violationsOf("historyEntry", "x".repeat(HistoryEntry.MAX_DATA_LENGTH + 1)))
                .singleElement().satisfies(violation -> assertThat(violation.field()).isEqualTo("historyEntry"));
    }

    @Test
    void theTextOfAnEntryHasOnlyCharactersThatCanBeStored() {
        for (String valid : List.of("Line\r\n\tone", "Umlaut \u00e4 and \ud83d\ude00")) {
            assertThat(HistoryEntry.violationsOf("historyEntry", valid)).as(valid).isEmpty();
        }
        for (String invalid : List.of("a\u0000b", "a\u001bb", "a\u0085b", "a\ud83d", "\ude00b")) {
            assertThat(HistoryEntry.violationsOf("historyEntry", invalid))
                    .containsExactly(Violation.of("historyEntry", Violation.CHARACTERS));
        }
        assertThat(HistoryEntry.violationsOf("historyEntry", "\u0000".repeat(HistoryEntry.MAX_DATA_LENGTH + 1)))
                .extracting(Violation::code).containsExactly(Violation.LENGTH, Violation.CHARACTERS);
    }

    private static <T, E extends HistoryEvent> void check(
            final Factory<T, E> factory, final T state, final Function<E, T> accessor) {
        E event = factory.create(DcisChange.UPDATED, state, HISTORY);
        assertThat(event.change()).isEqualTo(DcisChange.UPDATED);
        assertThat(event.history()).isSameAs(HISTORY);
        assertThat(accessor.apply(event)).isSameAs(state);
        assertThat(event).isInstanceOf(DcisEvent.class);
        assertThatNullPointerException().isThrownBy(() -> factory.create(null, state, HISTORY));
        assertThatNullPointerException().isThrownBy(() -> factory.create(DcisChange.UPDATED, null, HISTORY));
        assertThatNullPointerException().isThrownBy(() -> factory.create(DcisChange.UPDATED, state, null));
    }

    @FunctionalInterface
    private interface Factory<T, E> {
        E create(DcisChange change, T state, EventHistory history);
    }
}
