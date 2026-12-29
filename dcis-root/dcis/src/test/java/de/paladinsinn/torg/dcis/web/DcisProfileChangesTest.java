/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension.FragmentViewer;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges.Change;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.ChangeLogPort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The data that only the DCIS keeps for a profile in the changes of its history (ADR-056, ADR-064, ADR-066). */
class DcisProfileChangesTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BLOCKED = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final FragmentViewer OWNER = new FragmentViewer(true, true, Set.of("handler"), Set.of());
    private static final FragmentViewer PUBLIC = new FragmentViewer(false, false, Set.of(), Set.of());
    private static final FragmentViewer JUDGE = new FragmentViewer(false, true, Set.of("judge"), Set.of());
    private static final FragmentViewer ADMIN = new FragmentViewer(false, true, Set.of("admin"), Set.of());

    private final ChangeLogPort changeLog = mock(ChangeLogPort.class);
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final CatalogReferencePort catalog = mock(CatalogReferencePort.class);
    private final MessageLocalizer t = TestLocalizer.create();
    private final DcisProfileChanges changes = new DcisProfileChanges(changeLog, profiles,
            new Factions(catalog, "delphi-council"), t);

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @BeforeEach
    void useEnglish() {
        LocaleContextHolder.setLocale(Locale.UK);
    }

    @Test
    void theBlacklistShowsOnlyToTheViewersWhoManageTheProfile() {
        when(changeLog.findProfileData(PROFILE, 7)).thenReturn(List.of(new Change("blacklist", null, List.of(BLOCKED)),
                new Change("commanderFactions", List.of("a"), List.of("b")), new Change("somethingNew", 1, 2)));
        var blacklist = new ProfileChanges.Change("blacklist", null, List.of(BLOCKED));
        var factions = new ProfileChanges.Change("commanderFactions", List.of("a"), List.of("b"));

        assertThat(changes.changes(PROFILE, 7, OWNER)).containsExactly(blacklist, factions);
        assertThat(changes.changes(PROFILE, 7, PUBLIC)).containsExactly(factions);
    }

    @Test
    void theFieldsHaveLabels() {
        assertThat(changes.label("blacklist")).contains("Blacklist");
        assertThat(changes.label("commanderFactions")).contains("Commander factions");
        assertThat(changes.label("name")).isEmpty();
    }

    @Test
    void aBlockedUserWhomTheViewerDoesNotSeeHasNoName() {
        assertThat(blocked(OWNER)).as("unknown").isEqualTo("Hidden user profile " + BLOCKED);
        stored(UserProfile.builder().id(BLOCKED).name("SYN Blocked").publiclyVisible(false).build());
        assertThat(blocked(OWNER)).isEqualTo("Hidden user profile " + BLOCKED);
        assertThat(blocked(JUDGE)).isEqualTo("SYN Blocked");
        assertThat(blocked(ADMIN)).isEqualTo("SYN Blocked");
        stored(UserProfile.builder().id(BLOCKED).name("SYN Blocked").publiclyVisible(true).build());
        assertThat(blocked(OWNER)).isEqualTo("SYN Blocked");
        stored(UserProfile.builder().id(BLOCKED).name("SYN Blocked").publiclyVisible(true)
                .locked(java.time.OffsetDateTime.parse("2026-12-28T10:00:00Z")).build());
        assertThat(blocked(OWNER)).isEqualTo("Hidden user profile " + BLOCKED);
        stored(UserProfile.builder().id(BLOCKED).publiclyVisible(true).build());
        assertThat(blocked(ADMIN)).isEqualTo("Hidden user profile " + BLOCKED);
    }

    private void stored(final UserProfile profile) {
        when(profiles.findAllById(List.of(BLOCKED))).thenReturn(List.of(profile));
    }

    private String blocked(final FragmentViewer viewer) {
        return changes.text("blacklist", BLOCKED, viewer).orElseThrow();
    }

    @Test
    void aFactionHasItsNameAndOtherFieldsHaveNoText() {
        when(catalog.factionNames()).thenReturn(Map.of("syn-faction", "Synthetic Faction"));

        assertThat(changes.text("commanderFactions", "syn-faction", PUBLIC)).contains("Synthetic Faction");
        assertThat(changes.text("name", "SYN", PUBLIC)).isEmpty();
    }
}
