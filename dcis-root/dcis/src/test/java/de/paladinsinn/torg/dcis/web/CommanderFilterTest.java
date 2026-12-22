/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.web.model.Option;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The commander filter of the report list (ADR-056): the commander is a user profile that the reader may see; a
 * profile that the reader may not see is rejected exactly like an unknown one.
 */
class CommanderFilterTest {
    private static final UUID VISIBLE = UUID.fromString("90000000-0000-4000-8000-000000000003");
    private static final UUID HIDDEN = UUID.fromString("90000000-0000-4000-8000-000000000002");
    private static final UUID UNKNOWN = UUID.fromString("90000000-0000-4000-8000-0000000000ff");
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"),
            UUID.fromString("90000000-0000-4000-8000-000000000011"));
    private static final UserProfileFilter COMMANDERS = new UserProfileFilter(UserRole.COMMANDER, false);

    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final CommanderFilter filter = new CommanderFilter(profiles);

    private static UserProfile profile(final UUID id, final String name) {
        return UserProfile.builder().id(id).name(name).build();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void aBlankValueNamesNoCommander(final String value) {
        assertThat(filter.commander(value, ORGA)).isEmpty();
        verifyNoInteractions(profiles);
    }

    @Test
    void aVisibleProfileIsTheCommander() {
        UserProfile commander = profile(VISIBLE, "Test Commander");
        when(profiles.get(VISIBLE, ORGA)).thenReturn(commander);

        assertThat(filter.commander(" " + VISIBLE + " ", ORGA)).containsSame(commander);
    }

    @Test
    void aMalformedUnknownOrHiddenProfileIsTheSameInvalidFilter() {
        when(profiles.get(UNKNOWN, ORGA)).thenThrow(new UserProfileNotFoundException(UNKNOWN));
        when(profiles.get(HIDDEN, ORGA)).thenThrow(new OperativeAccessDeniedException("orga", null));

        List<InvalidFilterException> rejected = List.of("no-id", UNKNOWN.toString(), HIDDEN.toString()).stream()
                .map(this::rejection).toList();

        // The answer to a hidden profile is the answer to an unknown one: it reveals nothing about the profile.
        assertThat(rejected).allSatisfy(exception -> {
            assertThat(exception).isNotNull();
            assertThat(exception.parameter()).isEqualTo("commander");
            assertThat(exception).hasMessage("Filter rejected. parameter=commander").hasNoCause();
        });
    }

    private InvalidFilterException rejection(final String value) {
        try {
            filter.commander(value, ORGA);
            return null;
        } catch (InvalidFilterException rejected) {
            return rejected;
        }
    }

    @Test
    void otherFailuresAreNotHidden() {
        when(profiles.get(VISIBLE, ORGA)).thenThrow(new IllegalStateException("synthetic failure"));

        assertThatThrownBy(() -> filter.commander(VISIBLE.toString(), ORGA))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void theOptionsAreNoneAndTheVisibleCommandersOfAllPagesWithTheSelectedOneMarked() {
        List<UserProfile> first = IntStream.range(0, CommanderFilter.CHUNK)
                .mapToObj(i -> profile(new UUID(1L, i), "Commander " + i)).toList();
        UserProfile selected = profile(VISIBLE, "Test Commander");
        when(profiles.list(COMMANDERS, new PageRequest(0, CommanderFilter.CHUNK), ORGA))
                .thenReturn(new Page<>(first, 0, CommanderFilter.CHUNK, CommanderFilter.CHUNK + 1L));
        when(profiles.list(COMMANDERS, new PageRequest(1, CommanderFilter.CHUNK), ORGA))
                .thenReturn(new Page<>(List.of(selected), 1, CommanderFilter.CHUNK, CommanderFilter.CHUNK + 1L));

        List<Option> options = filter.options(selected, ORGA, "All commanders");

        assertThat(options).hasSize(CommanderFilter.CHUNK + 2);
        assertThat(options.getFirst()).isEqualTo(new Option("", "All commanders", false));
        assertThat(options.get(1)).isEqualTo(new Option(new UUID(1L, 0).toString(), "Commander 0", false));
        assertThat(options.getLast()).isEqualTo(new Option(VISIBLE.toString(), "Test Commander", true));
        assertThat(options).filteredOn(Option::selected).hasSize(1);
        verify(profiles).list(COMMANDERS, new PageRequest(1, CommanderFilter.CHUNK), ORGA);
    }

    @Test
    void withoutSelectionTheOptionWithoutCommanderIsSelected() {
        when(profiles.list(any(), any(), any())).thenReturn(new Page<>(List.of(profile(VISIBLE, "Test Commander")),
                0, CommanderFilter.CHUNK, 1));

        assertThat(filter.options(null, ORGA, "All")).containsExactly(new Option("", "All", true),
                new Option(VISIBLE.toString(), "Test Commander", false));
    }

    @Test
    void aSelectedProfileWithoutTheRoleCommanderIsOfferedSecond() {
        UserProfile former = profile(HIDDEN, "Former Commander");
        when(profiles.list(any(), any(), any())).thenReturn(new Page<>(List.of(profile(VISIBLE, "Test Commander")),
                0, CommanderFilter.CHUNK, 1));

        assertThat(filter.options(former, ORGA, "All")).containsExactly(new Option("", "All", false),
                new Option(HIDDEN.toString(), "Former Commander", true),
                new Option(VISIBLE.toString(), "Test Commander", false));
    }

    @Test
    void noVisibleCommanderLeavesTheOptionWithoutCommander() {
        when(profiles.list(any(), any(), any())).thenReturn(new Page<>(List.of(), 0, CommanderFilter.CHUNK, 0));

        assertThat(filter.options(null, ORGA, "All")).containsExactly(new Option("", "All", true));
    }
}
