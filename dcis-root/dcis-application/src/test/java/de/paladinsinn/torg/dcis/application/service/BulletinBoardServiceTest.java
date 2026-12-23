/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.BriefingTeaser;
import de.paladinsinn.torg.dcis.application.port.in.NoteTeaser;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.NoteToOperativesPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ALPHA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.ANONYMOUS;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.BETA;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CATALOG;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.CLOCK;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.NOW;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.PLAYER_A;
import static de.paladinsinn.torg.dcis.application.service.ServiceFixtures.UNKNOWN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The public bulletin board: the active notes to operatives and the briefings with open places of a faction. The
 * stub ports apply the rules of the stores to generated data, so the tests check the numbers of the entries only.
 */
class BulletinBoardServiceTest {
    private static final PageRequest PAGE = new PageRequest(0, 20);

    private final List<NoteToOperatives> noteStore = new ArrayList<>();
    private final List<Briefing> briefingStore = new ArrayList<>();
    private final List<Mission> missionStore = new ArrayList<>();
    private final List<BriefingFilter> briefingFilters = new ArrayList<>();

    private NoteToOperativesPersistencePort notes;
    private BriefingPersistencePort briefings;
    private MissionPersistencePort missions;
    private BulletinBoardService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        notes = mock(NoteToOperativesPersistencePort.class);
        briefings = mock(BriefingPersistencePort.class);
        missions = mock(MissionPersistencePort.class);
        service = new BulletinBoardService(notes, briefings, missions, CATALOG, CLOCK);

        when(notes.search(any(), any(), any(), any())).thenAnswer(call -> {
            String faction = call.getArgument(0);
            OffsetDateTime publishedBefore = call.getArgument(2);
            return page(noteStore, note -> note.isAssignedTo(faction) && !note.isDeleted()
                    && (publishedBefore == null || !note.getPublishDate().isAfter(publishedBefore)),
                    call.getArgument(3));
        });
        when(briefings.searchOfPublishedMissions(any(), any(), any())).thenAnswer(call -> {
            String faction = call.getArgument(0);
            BriefingFilter filter = call.getArgument(1);
            briefingFilters.add(filter);
            return page(briefingStore, briefing -> briefing.getFaction().equals(faction) && !briefing.isDeleted()
                    && (filter.from() == null || !briefing.getDate().isBefore(filter.from()))
                    && (!filter.openPlacesOnly() || briefing.openPlaces() > 0), call.getArgument(2));
        });
        when(missions.findByIds(any())).thenAnswer(call -> ((Collection<UUID>) call.getArgument(0)).stream()
                .map(id -> missionStore.stream().filter(mission -> mission.getId().equals(id)).findFirst()
                        .orElse(null))
                .filter(Objects::nonNull).toList());
    }

    @Test
    void requiresAllCollaborators() {
        assertThatNullPointerException().isThrownBy(
                () -> new BulletinBoardService(null, briefings, missions, CATALOG, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new BulletinBoardService(notes, null, missions, CATALOG, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new BulletinBoardService(notes, briefings, null, CATALOG, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new BulletinBoardService(notes, briefings, missions, null, CLOCK));
        assertThatNullPointerException().isThrownBy(
                () -> new BulletinBoardService(notes, briefings, missions, CATALOG, null));
    }

    @Test
    void theBoardShowsThePublishedNotesOfTheFactionThatAreActiveOnTheDay() {
        notes(120, ALPHA, NOW.minusDays(2), NOW.minusDays(1), false);
        notes(30, ALPHA, NOW.minusDays(2), NOW.plusDays(10), false);
        notes(20, ALPHA, NOW.plusDays(1), NOW.minusDays(1), false);
        notes(10, ALPHA, NOW.minusDays(2), NOW.minusDays(1), true);
        notes(15, BETA, NOW.minusDays(2), NOW.minusDays(1), false);

        List<NoteTeaser> today = service.activeNotes(ALPHA, null);

        assertThat(today).hasSize(120)
                .allSatisfy(teaser -> assertThat(teaser.end()).isAfter(teaser.start()));
        assertThat(service.activeNotes(ALPHA, NOW.plusDays(15))).as("unpublished notes stay hidden").hasSize(150);
        assertThat(service.activeNotes(ALPHA, NOW.minusDays(5))).isEmpty();
        assertThat(service.activeNotes(BETA, NOW)).hasSize(15);
    }

    @Test
    void theBoardShowsTheBriefingsWithOpenPlacesFromTheDate() {
        Mission first = mission();
        Mission second = mission();
        briefings(40, first.getId(), ALPHA, NOW.plusDays(1), 5, 0);
        briefings(25, second.getId(), ALPHA, NOW.plusDays(3), 3, 1);
        briefings(12, first.getId(), ALPHA, NOW.plusDays(2), 1, 0);
        briefings(9, first.getId(), ALPHA, NOW.plusDays(2), 3, 3);
        briefings(7, UUID.randomUUID(), ALPHA, NOW.plusDays(4), 5, 0);
        briefings(6, first.getId(), ALPHA, NOW.minusDays(1), 5, 0);
        briefings(5, first.getId(), BETA, NOW.plusDays(1), 5, 0);

        Page<BriefingTeaser> page = service.openBriefings(ALPHA, null, PAGE, PLAYER_A);
        List<BriefingTeaser> all = service.openBriefings(ALPHA, null, new PageRequest(0, 100), PLAYER_A).content();

        assertThat(page.content()).hasSize(20);
        assertThat(page.totalElements()).isEqualTo(72);
        assertThat(all).hasSize(72);
        assertThat(all).filteredOn(teaser -> teaser.missionName() == null).as("of an unknown mission").hasSize(7);
        assertThat(all).filteredOn(teaser -> teaser.openPlaces() == 4).hasSize(47);
        assertThat(all).filteredOn(teaser -> teaser.openPlaces() == 1).hasSize(25);
        assertThat(service.openBriefings(ALPHA, NOW.plusDays(3), PAGE, PLAYER_A).totalElements()).isEqualTo(32);
        // a time before now counts as now: the board never shows briefings of the past
        assertThat(service.openBriefings(ALPHA, NOW.minusDays(2), PAGE, PLAYER_A).totalElements()).isEqualTo(72);
        assertThat(service.openBriefings(BETA, null, PAGE, PLAYER_A).totalElements()).isEqualTo(5);
        assertThat(briefingFilters).allSatisfy(filter -> {
            assertThat(filter.openPlacesOnly()).isTrue();
            assertThat(filter.includeDeleted()).isFalse();
            assertThat(filter.from()).isNotNull().isAfterOrEqualTo(NOW);
        });
    }

    @Test
    void onlySignedInCallersSeeTheLocationOfTheBriefings() {
        Mission mission = mission();
        briefings(30, mission.getId(), ALPHA, NOW.plusDays(1), 5, 0);

        List<BriefingTeaser> signedIn = service.openBriefings(ALPHA, null, PAGE, PLAYER_A).content();
        List<BriefingTeaser> anonymous = service.openBriefings(ALPHA, null, PAGE, ANONYMOUS).content();

        assertThat(signedIn).hasSize(20).filteredOn(teaser -> teaser.location() != null).hasSize(20);
        assertThat(anonymous).hasSize(20).filteredOn(teaser -> teaser.location() == null).hasSize(20);
        assertThat(service.openBriefings(ALPHA, null, new PageRequest(1, 20), ANONYMOUS).content())
                .hasSize(10).allSatisfy(teaser -> assertThat(teaser.location()).isNull());
    }

    @Test
    void anEmptyPageOfBriefingsReadsNoMissions() {
        assertThat(service.openBriefings(ALPHA, NOW, PAGE, ANONYMOUS).totalElements()).isZero();
        verify(missions, never()).findByIds(any());
    }

    @Test
    void anUnknownFactionHasNoBulletinBoard() {
        assertThatThrownBy(() -> service.activeNotes(UNKNOWN, NOW)).isInstanceOf(UnknownFactionException.class);
        assertThatThrownBy(() -> service.openBriefings(UNKNOWN, NOW, PAGE, ANONYMOUS))
                .isInstanceOf(UnknownFactionException.class);
        verify(notes, never()).search(any(), any(), any(), any());
        verify(briefings, never()).searchOfPublishedMissions(any(), any(), any());
    }

    // ---- helpers ----

    private static <T> Page<T> page(final List<T> store, final Predicate<T> test, final PageRequest request) {
        List<T> matching = store.stream().filter(test).toList();
        int from = Math.min(request.page() * request.size(), matching.size());
        int to = Math.min(from + request.size(), matching.size());
        return new Page<>(matching.subList(from, to), request.page(), request.size(), matching.size());
    }

    private void notes(final int count, final String faction, final OffsetDateTime publishDate,
                       final OffsetDateTime start, final boolean deleted) {
        for (int index = 0; index < count; index++) {
            noteStore.add(NoteToOperatives.builder()
                    .id(UUID.randomUUID())
                    .name("SYN Note " + index)
                    .faction(faction)
                    .description("Synthetic rumour.")
                    .internalNote("Synthetic internal note.")
                    .publishDate(publishDate)
                    .start(start)
                    .period(Period.ofMonths(1))
                    .deleted(deleted ? NOW : null)
                    .build());
        }
    }

    private Mission mission() {
        Mission mission = Mission.builder().id(UUID.randomUUID()).name("SYN Mission").published(true).build();
        missionStore.add(mission);
        return mission;
    }

    /** Generated briefings, each with one confirmed and one tentative registration. */
    private void briefings(final int count, final UUID mission, final String faction, final OffsetDateTime date,
                           final int maxOperatives, final int reservedPlaces) {
        for (int index = 0; index < count; index++) {
            briefingStore.add(Briefing.builder()
                    .id(UUID.randomUUID())
                    .mission(mission)
                    .faction(faction)
                    .date(date)
                    .location("SYN location")
                    .maxOperatives(maxOperatives)
                    .reservedPlaces(reservedPlaces)
                    .participant(OperativeParticipant.tentative(UUID.randomUUID())
                            .withStatus(ParticipationStatus.CONFIRMED))
                    .participant(OperativeParticipant.tentative(UUID.randomUUID()))
                    .build());
        }
    }
}
