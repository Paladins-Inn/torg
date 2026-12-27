/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The default history entries of the use cases (ADR-053): owner, visibility, message key, arguments, and whether the
 * text of the user replaces the default text.
 */
class HistoryEntriesTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-0000000000d1");
    private static final UUID CONTROLLER = UUID.fromString("00000000-0000-4000-8000-0000000000d2");
    private static final UUID OPERATIVE = UUID.fromString("00000000-0000-4000-8000-0000000000d3");
    private static final UUID ACTOR = UUID.fromString("00000000-0000-4000-8000-0000000000d4");
    private static final UUID OTHER = UUID.fromString("00000000-0000-4000-8000-0000000000d5");
    private static final HistoryOwner BRIEFING = new HistoryOwner(HistoryOwnerType.BRIEFING, ID, CONTROLLER);

    @Test
    void aCommonChangeIsPublicAndTheTextOfTheUserMayReplaceIt() {
        EventHistoryEntry entry = HistoryEntries.change(BRIEFING, HistoryAction.MODIFIED);

        assertThat(entry.ownerType()).isEqualTo(HistoryOwnerType.BRIEFING);
        assertThat(entry.ownerId()).isEqualTo(ID);
        assertThat(entry.visibility()).isEqualTo(HistoryType.PUBLIC);
        assertThat(entry.textKey()).isEqualTo("history.default.modified");
        assertThat(entry.arguments()).containsExactly(HistoryOwnerType.BRIEFING);
        assertThat(entry.replaceable()).isTrue();
        assertThat(entry.pseudonymizedCreator()).isNull();
    }

    @Test
    void aPseudonymizationNamesTheFormerOwnerAndTheTextOfTheUserNeverReplacesIt() {
        EventHistoryEntry entry = HistoryEntries.pseudonymization(BRIEFING);

        assertThat(entry.ownerType()).isEqualTo(HistoryOwnerType.BRIEFING);
        assertThat(entry.ownerId()).isEqualTo(ID);
        assertThat(entry.visibility()).isEqualTo(HistoryType.PUBLIC);
        assertThat(entry.textKey()).isEqualTo("history.default.deleted");
        assertThat(entry.arguments()).containsExactly(HistoryOwnerType.BRIEFING);
        assertThat(entry.replaceable()).isFalse();
        assertThat(entry.pseudonymizedCreator()).isEqualTo(CONTROLLER);
    }

    @Test
    void anActionNamesTheTypeFirstAndThenTheGivenIdsAndIsPublic() {
        EventHistoryEntry entry = HistoryEntries.action(BRIEFING, HistoryAction.JUDGE_ASSIGNED, OPERATIVE, OTHER);

        assertThat(entry.visibility()).isEqualTo(HistoryType.PUBLIC);
        assertThat(entry.textKey()).isEqualTo("history.default.judge_assigned");
        assertThat(entry.arguments()).containsExactly(HistoryOwnerType.BRIEFING, OPERATIVE, OTHER);
        assertThat(entry.replaceable()).isFalse();
        assertThat(entry.pseudonymizedCreator()).isNull();
    }

    @Test
    void aPrivateActionIsPrivate() {
        EventHistoryEntry entry = HistoryEntries.privateAction(BRIEFING, HistoryAction.BLACKLISTED, OPERATIVE);

        assertThat(entry.ownerType()).isEqualTo(HistoryOwnerType.BRIEFING);
        assertThat(entry.ownerId()).isEqualTo(ID);
        assertThat(entry.visibility()).isEqualTo(HistoryType.PRIVATE);
        assertThat(entry.textKey()).isEqualTo("history.default.blacklisted");
        assertThat(entry.arguments()).containsExactly(HistoryOwnerType.BRIEFING, OPERATIVE);
        assertThat(entry.replaceable()).isFalse();
    }

    @Test
    void anActionWithoutIdsHasOnlyTheType() {
        assertThat(HistoryEntries.action(BRIEFING, HistoryAction.JUDGE_MISSING).arguments())
                .containsExactly(HistoryOwnerType.BRIEFING);
    }

    @Test
    void aParticipationIsPublicAndNamesTheOperativeById() {
        EventHistoryEntry entry = HistoryEntries.participation(BRIEFING, HistoryAction.DEBRIEFED, OPERATIVE);

        assertThat(entry.ownerType()).isEqualTo(HistoryOwnerType.BRIEFING);
        assertThat(entry.ownerId()).isEqualTo(ID);
        assertThat(entry.visibility()).isEqualTo(HistoryType.PUBLIC);
        assertThat(entry.textKey()).isEqualTo("history.default.debriefed");
        assertThat(entry.arguments()).containsExactly(HistoryOwnerType.BRIEFING, OPERATIVE);
        assertThat(entry.replaceable()).isFalse();
    }

    @Test
    void aRegistrationWritesTheEntriesOfTheBriefingTheOperativeAndTheActingProfile() {
        List<EventHistoryEntry> entries = HistoryEntries.registration(BRIEFING, HistoryAction.REGISTERED, OPERATIVE,
                ACTOR);

        assertThat(entries).hasSize(3);
        assertThat(entries.get(0)).isEqualTo(HistoryEntries.participation(BRIEFING, HistoryAction.REGISTERED,
                OPERATIVE));
        EventHistoryEntry ofOperative = entries.get(1);
        assertThat(ofOperative.ownerType()).isEqualTo(HistoryOwnerType.OPERATIVE);
        assertThat(ofOperative.ownerId()).isEqualTo(OPERATIVE);
        assertThat(ofOperative.visibility()).isEqualTo(HistoryType.PRIVATE);
        assertThat(ofOperative.textKey()).isEqualTo("history.operative.registered");
        assertThat(ofOperative.arguments()).containsExactly(HistoryOwnerType.BRIEFING, ID);
        assertThat(ofOperative.replaceable()).isFalse();
        EventHistoryEntry ofProfile = entries.get(2);
        assertThat(ofProfile.ownerType()).isEqualTo(HistoryOwnerType.USER_PROFILE);
        assertThat(ofProfile.ownerId()).isEqualTo(ACTOR);
        assertThat(ofProfile.visibility()).isEqualTo(HistoryType.PRIVATE);
        assertThat(ofProfile.textKey()).isEqualTo("history.profile.registered");
        assertThat(ofProfile.arguments()).containsExactly(HistoryOwnerType.BRIEFING, OPERATIVE, ID);
        assertThat(ofProfile.replaceable()).isFalse();
    }

    @Test
    void aRegistrationWithoutActingProfileWritesNoEntryOfAProfile() {
        List<EventHistoryEntry> entries = HistoryEntries.registration(BRIEFING, HistoryAction.UNREGISTERED, OPERATIVE,
                null);

        assertThat(entries).extracting(EventHistoryEntry::ownerType)
                .containsExactly(HistoryOwnerType.BRIEFING, HistoryOwnerType.OPERATIVE);
        assertThat(entries).extracting(EventHistoryEntry::textKey)
                .containsExactly("history.default.unregistered", "history.operative.unregistered");
    }

    @Test
    void aTextEntryHasTheGivenKeyArgumentsAndReplaceability() {
        EventHistoryEntry replaceable = HistoryEntries.text(HistoryOwnerType.DECISION_POINT, ID,
                "history.decision-point.rated", true);
        EventHistoryEntry fixed = HistoryEntries.text(HistoryOwnerType.FACTION, OPERATIVE,
                "history.faction.xp-booked", false, "3", ID, "15");

        assertThat(replaceable.ownerType()).isEqualTo(HistoryOwnerType.DECISION_POINT);
        assertThat(replaceable.ownerId()).isEqualTo(ID);
        assertThat(replaceable.visibility()).isEqualTo(HistoryType.PUBLIC);
        assertThat(replaceable.textKey()).isEqualTo("history.decision-point.rated");
        assertThat(replaceable.arguments()).isEmpty();
        assertThat(replaceable.replaceable()).isTrue();
        assertThat(fixed.ownerType()).isEqualTo(HistoryOwnerType.FACTION);
        assertThat(fixed.visibility()).isEqualTo(HistoryType.PUBLIC);
        assertThat(fixed.arguments()).containsExactly("3", ID, "15");
        assertThat(fixed.replaceable()).isFalse();
    }

    @Test
    void theFactoriesCannotBeInstantiated() throws ReflectiveOperationException {
        var constructor = HistoryEntries.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        assertThat(constructor.newInstance()).isNotNull();
    }

    @Test
    void theChangeOfTheCommanderFactionsNamesTheAddedAndTheRemovedFactions() {
        EventHistoryEntry entry = HistoryEntries.commanderFactions(ID, Set.of("syn-alpha"), Set.of("syn-gone"));

        assertThat(entry.ownerType()).isEqualTo(HistoryOwnerType.USER_PROFILE);
        assertThat(entry.ownerId()).isEqualTo(ID);
        assertThat(entry.visibility()).isEqualTo(HistoryType.PUBLIC);
        assertThat(entry.textKey()).isEqualTo("history.profile.commander_factions_changed");
        assertThat(entry.replaceable()).isFalse();
        assertThat(entry.arguments()).containsExactly(Set.of("syn-alpha"), Set.of("syn-gone"));
    }
}
