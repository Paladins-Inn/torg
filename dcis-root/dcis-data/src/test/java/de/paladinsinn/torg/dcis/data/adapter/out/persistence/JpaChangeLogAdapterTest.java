/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.core.persistence.history.ChangeKind;
import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import de.paladinsinn.torg.core.persistence.history.FieldChange;
import de.paladinsinn.torg.core.persistence.history.ObjectChange;
import de.paladinsinn.torg.core.persistence.history.ObjectRevision;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges.Change;
import de.paladinsinn.torg.dcis.application.port.out.ChangeLogPort.RecordedChange;
import de.paladinsinn.torg.dcis.data.model.Operative;
import de.paladinsinn.torg.dcis.data.model.UserProfileBlacklistEntry;
import de.paladinsinn.torg.dcis.data.model.UserProfileCommanderFaction;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** The change log gives the fields the names of the domain model (ADR-066). */
class JpaChangeLogAdapterTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-000000000001");

    private final ChangeLog changeLog = mock(ChangeLog.class);
    private final JpaChangeLogAdapter adapter = new JpaChangeLogAdapter(changeLog);

    private void recorded(final ChangeKind kind, final FieldChange... fields) {
        when(changeLog.find(Operative.class, ID, 7)).thenReturn(Optional.of(new ObjectChange(
                new ObjectRevision(7L, Instant.EPOCH, null, kind), true, List.of(fields))));
    }

    @Test
    void theFieldsHaveTheNamesOfTheDomainModel() {
        recorded(ChangeKind.CHANGED, new FieldChange("factionSlug", "a", "b"), new FieldChange("cosmSlug", "c", "d"),
                new FieldChange("name", null, "SYN"));
        when(changeLog.findState(Operative.class, ID, 7)).thenReturn(Optional.of(Map.of("name", "SYN")));

        assertThat(adapter.find(HistoryOwnerType.OPERATIVE, ID, 7)).contains(new RecordedChange(false, true,
                List.of(new Change("faction", "a", "b"), new Change("cosm", "c", "d"), new Change("name", null, "SYN")),
                Map.of("name", "SYN")));
    }

    @Test
    void aCreationIsNamedAndAMissingStateIsEmpty() {
        recorded(ChangeKind.CREATED);
        when(changeLog.findState(any(), any(), eq(7L))).thenReturn(Optional.empty());

        assertThat(adapter.find(HistoryOwnerType.OPERATIVE, ID, 7)).contains(new RecordedChange(true, true, List.of(),
                Map.of()));
    }

    @ParameterizedTest
    @EnumSource(value = HistoryOwnerType.class, mode = EnumSource.Mode.EXCLUDE, names = {"USER_PROFILE", "HANDLER",
        "COMMANDER", "JUDGE", "ORGA"})
    void everyDataObjectOfTheDcisHasItsEntity(final HistoryOwnerType type) {
        when(changeLog.find(any(), any(), eq(7L))).thenReturn(Optional.empty());

        assertThat(adapter.find(type, ID, 7)).isEmpty();

        verify(changeLog).find(any(), eq(ID), eq(7L));
    }

    @ParameterizedTest
    @EnumSource(value = HistoryOwnerType.class, names = {"USER_PROFILE", "HANDLER", "COMMANDER", "JUDGE", "ORGA"})
    void aUserProfileBelongsToTorgSecurity(final HistoryOwnerType type) {
        assertThat(adapter.find(type, ID, 7)).isEmpty();
        verifyNoInteractions(changeLog);
    }

    @Test
    void theDataOfAProfileHasTheNamesOfItsFields() {
        when(changeLog.findMembers(UserProfileBlacklistEntry.class, "profile", ID, "blocked", 7))
                .thenReturn(Optional.of(new FieldChange("blocked", List.of(), List.of(ID))));
        when(changeLog.findMembers(UserProfileCommanderFaction.class, "profile", ID, "faction", 7))
                .thenReturn(Optional.of(new FieldChange("faction", List.of("a"), List.of("b"))));

        assertThat(adapter.findProfileData(ID, 7)).containsExactly(new Change("blacklist", List.of(), List.of(ID)),
                new Change("commanderFactions", List.of("a"), List.of("b")));
        assertThat(adapter.findProfileData(UUID.randomUUID(), 7)).isEmpty();
    }
}
