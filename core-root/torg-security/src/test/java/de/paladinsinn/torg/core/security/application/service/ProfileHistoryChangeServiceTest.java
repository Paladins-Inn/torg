/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges.Change;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryEntryNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeExtension;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeLogPort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeLogPort.RecordedChange;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension.FragmentViewer;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Every reader gets exactly the changed fields that the reader sees on the profile (ADR-064, ADR-066). */
class ProfileHistoryChangeServiceTest {
    private static final String ISSUER = "https://sso.example.test/realms/synthetic";
    private static final Instant NOW = Instant.parse("2026-12-28T12:00:00Z");
    private static final UUID PROFILE = UUID.fromString("0a000000-0000-4000-8000-000000000001");
    private static final UUID READER = UUID.fromString("0a000000-0000-4000-8000-000000000002");
    private static final UUID ENTRY = UUID.fromString("0c000000-0000-4000-8000-000000000001");
    private static final long REVISION = 7L;
    private static final List<Change> EVERY_FIELD = List.of(new Change("userName", "syn-a", "syn-b"),
            new Change("name", "SYN A", "SYN B"), new Change("roles", List.of("handler"), List.of("handler", "orga")),
            new Change("timeZone", "UTC", "Europe/Berlin"), new Change("preferredNotificationChannel", null, "EMAIL"),
            new Change("locked", null, NOW), new Change("closedAt", null, NOW), new Change("purgeAfter", null, NOW),
            new Change("retentionHold", false, true), new Change("somethingNew", "x", "y"));

    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final ProfileHistoryPersistencePort history = mock(ProfileHistoryPersistencePort.class);
    private final ProfileChangeLogPort changeLog = mock(ProfileChangeLogPort.class);
    private final ProfileChangeExtension extension = mock(ProfileChangeExtension.class);
    private final ProfileHistoryChangeService service = new ProfileHistoryChangeService(profiles, history, changeLog,
            new ProfileAccess(Fixtures.dcisPolicy(true)), List.of(extension));

    @BeforeEach
    void setUp() {
        when(profiles.findById(PROFILE)).thenReturn(Optional.of(profile(true)));
        when(extension.changes(any(), anyLong(), any())).thenReturn(List.of());
        entry(HistoryVisibility.PUBLIC, REVISION);
        recorded(true, EVERY_FIELD);
    }

    private static UserProfile profile(final boolean visible) {
        return UserProfile.builder().id(PROFILE).version(1L).created(NOW).modified(NOW).issuer(ISSUER).subject("owner")
                .userName("syn-b").name("SYN B").timeZone("UTC").publiclyVisible(visible).roles(Set.of("handler")).build();
    }

    private void entry(final HistoryVisibility visibility, final Long revision) {
        when(history.findById(ENTRY)).thenReturn(Optional.of(new ProfileHistoryEvent(ENTRY, PROFILE, null,
                ProfileHistoryType.MODIFIED, null, NOW, visibility, revision)));
    }

    private void recorded(final boolean visible, final List<Change> changes) {
        when(changeLog.find(PROFILE, REVISION)).thenReturn(Optional.of(new RecordedChange(false, true, changes)));
        when(changeLog.wasPubliclyVisible(PROFILE, REVISION)).thenReturn(visible);
    }

    private static SecurityCaller reader(final String... roles) {
        return new SecurityCaller(READER, ISSUER, "reader", Set.of(roles));
    }

    private static SecurityCaller owner() {
        return new SecurityCaller(PROFILE, ISSUER, "owner", Set.of("handler"));
    }

    private List<String> fields(final SecurityCaller caller) {
        return service.changes(PROFILE, ENTRY, caller).changes().stream().map(Change::field).toList();
    }

    @Test
    void eachRoleSeesTheFieldsThatItSeesOnTheProfile() {
        assertThat(fields(SecurityCaller.anonymous())).containsExactly("userName", "name", "roles");
        assertThat(fields(reader("handler"))).containsExactly("userName", "name", "roles");
        assertThat(fields(reader("judge"))).containsExactly("userName", "name", "roles", "timeZone");
        assertThat(fields(owner())).containsExactly("userName", "name", "roles", "timeZone",
                "preferredNotificationChannel");
        assertThat(fields(reader("admin"))).containsExactly("userName", "name", "roles", "timeZone",
                "preferredNotificationChannel", "locked", "closedAt", "purgeAfter", "retentionHold");
    }

    @Test
    void theAnswerNamesTheKindOfTheChange() {
        when(changeLog.find(PROFILE, REVISION)).thenReturn(Optional.of(new RecordedChange(true, false,
                List.of(new Change("name", null, "SYN")))));

        assertThat(service.changes(PROFILE, ENTRY, owner())).isEqualTo(new ProfileChanges(ENTRY, true, false,
                List.of(new Change("name", null, "SYN"))));
    }

    @Test
    void theApplicationAddsItsOwnFields() {
        Change added = new Change("blacklist", List.of(), List.of(READER));
        when(extension.changes(eq(PROFILE), eq(REVISION), any())).thenAnswer(call ->
                call.<FragmentViewer>getArgument(2).manages() ? List.of(added) : List.of());
        when(changeLog.find(PROFILE, REVISION)).thenReturn(Optional.empty());

        assertThat(service.changes(PROFILE, ENTRY, reader("judge"))).isEqualTo(new ProfileChanges(ENTRY, false, true,
                List.of(added)));
        assertThat(fields(reader("handler"))).isEmpty();
    }

    @Test
    void theTimeBeforeThePublicationStaysHiddenFromThePublic() {
        List<Change> changes = List.of(new Change("name", "SYN A", "SYN B"), new Change("roles", List.of("orga"), null),
                new Change("publiclyVisible", false, true));
        recorded(true, changes);
        assertThat(service.changes(PROFILE, ENTRY, reader("handler")).changes())
                .containsExactly(new Change("name", null, "SYN B", true));
        assertThat(service.changes(PROFILE, ENTRY, reader("judge")).changes()).isEqualTo(changes);

        recorded(false, changes);
        assertThat(fields(reader("handler"))).isEmpty();
        assertThat(fields(owner())).containsExactly("name", "roles", "publiclyVisible");
    }

    @Test
    void aChangeOfTheApplicationAloneStaysHiddenWhileTheProfileIsHidden() {
        when(extension.changes(any(), anyLong(), any())).thenReturn(List.of(new Change("factions", "SYN A", "SYN B")));
        when(changeLog.find(PROFILE, REVISION)).thenReturn(Optional.empty());
        assertThat(fields(reader("handler"))).as("a public profile").containsExactly("factions");

        when(changeLog.wasPubliclyVisible(PROFILE, REVISION)).thenReturn(false);
        assertThat(fields(reader("handler"))).isEmpty();
        assertThat(fields(SecurityCaller.anonymous())).isEmpty();
        assertThat(fields(owner())).containsExactly("factions");
        assertThat(fields(reader("judge"))).containsExactly("factions");
    }

    @Test
    void thePublicationHidesTheFormerValuesOfTheApplicationAsWell() {
        when(extension.changes(any(), anyLong(), any())).thenReturn(List.of(new Change("factions", "SYN A", "SYN B"),
                new Change("removed", "SYN A", null)));
        recorded(true, List.of(new Change("publiclyVisible", false, true)));

        assertThat(service.changes(PROFILE, ENTRY, reader("handler")).changes())
                .containsExactly(new Change("factions", null, "SYN B", true));
        assertThat(service.changes(PROFILE, ENTRY, reader("judge")).changes())
                .contains(new Change("factions", "SYN A", "SYN B"), new Change("removed", "SYN A", null));
    }

    @Test
    void aRoleOfTheProfileListSeesTheLeanViewOfAHiddenProfile() {
        ProfileHistoryChangeService codex = new ProfileHistoryChangeService(profiles, history, changeLog,
                new ProfileAccess(Fixtures.leanPublicPolicy()), List.of());
        recorded(false, EVERY_FIELD);

        assertThat(codex.changes(PROFILE, ENTRY, reader(Fixtures.CHIEF)).changes()).extracting(Change::field)
                .containsExactly("userName", "name", "roles");
    }

    @Test
    void onlyAReadableEntryWithARevisionHasChanges() {
        entry(HistoryVisibility.PRIVATE, REVISION);
        assertThat(fields(owner())).isNotEmpty();
        assertNotFound(reader("handler"), ENTRY);
        entry(HistoryVisibility.SECRET, REVISION);
        assertNotFound(owner(), ENTRY);
        assertThat(fields(reader("orga"))).as("orga reads every entry, but only the lean fields")
                .containsExactly("userName", "name", "roles");
        entry(HistoryVisibility.PUBLIC, null);
        assertNotFound(owner(), ENTRY);
        UUID foreign = UUID.randomUUID();
        when(history.findById(foreign)).thenReturn(Optional.of(new ProfileHistoryEvent(foreign, READER, null,
                ProfileHistoryType.MODIFIED, null, NOW, HistoryVisibility.PUBLIC, REVISION)));
        assertNotFound(reader("admin"), foreign);
        assertNotFound(reader("admin"), UUID.randomUUID());
    }

    private void assertNotFound(final SecurityCaller caller, final UUID entry) {
        assertThatThrownBy(() -> service.changes(PROFILE, entry, caller))
                .isInstanceOf(ProfileHistoryEntryNotFoundException.class).hasMessageContaining(entry.toString());
    }

    @Test
    void aHiddenOrMissingProfileHasNoHistory() {
        when(profiles.findById(PROFILE)).thenReturn(Optional.of(profile(false)));

        assertThatThrownBy(() -> service.changes(PROFILE, ENTRY, reader("handler")))
                .isInstanceOf(ProfileNotFoundException.class);
        assertThatThrownBy(() -> service.changes(READER, ENTRY, reader("admin")))
                .isInstanceOf(ProfileNotFoundException.class);
        verifyNoInteractions(changeLog);
    }
}
