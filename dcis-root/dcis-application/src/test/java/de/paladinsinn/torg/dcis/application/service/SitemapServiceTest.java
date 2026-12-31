/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.SitemapQuery.SitemapPage;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The sitemap of the DCIS (ADR-069) lists the public pages of an anonymous visitor. Every rule of the operatives is
 * checked on its own: the faction exists and is not deleted, the operative is neither retired (deleted and frozen
 * included) nor pseudonymised, and its owner has an active profile, or it has no owner.
 */
class SitemapServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private static final OffsetDateTime MODIFIED = OffsetDateTime.parse("2026-12-30T08:00:00Z");
    private static final String FACTION = "delphi-council";
    private static final String OTHER = "cyberpapacy";

    private final FactionPersistencePort factions = mock(FactionPersistencePort.class);
    private final OperativePersistencePort operatives = mock(OperativePersistencePort.class);
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final MissionPersistencePort missions = mock(MissionPersistencePort.class);
    private final DecisionPointPersistencePort decisionPoints = mock(DecisionPointPersistencePort.class);
    private final SitemapService service = new SitemapService(factions, operatives, profiles, missions,
            decisionPoints, Clock.fixed(NOW, ZoneOffset.UTC));

    private final UserProfile active = profile(null, null);
    private final UserProfile locked = profile(null, MODIFIED);
    private final UserProfile closed = profile(MODIFIED, null);

    private static UserProfile profile(final OffsetDateTime deleted, final OffsetDateTime locked) {
        return UserProfile.builder().id(UUID.randomUUID()).userName("synthetic").name("Synthetic")
                .deleted(deleted).locked(locked).build();
    }

    private static Operative operative(final String faction, final UUID owner) {
        return Operative.builder().id(UUID.randomUUID()).name("Agent").faction(faction).owner(owner)
                .modified(MODIFIED).build();
    }

    private static Faction faction(final String slug, final OffsetDateTime deleted) {
        return Faction.builder().id(UUID.randomUUID()).slug(slug).name(slug).modified(MODIFIED).deleted(deleted)
                .build();
    }

    private static <T> Page<T> page(final List<T> content) {
        return new Page<>(content, 0, SitemapService.PAGE_SIZE, content.size());
    }

    private static List<String> paths(final List<SitemapPage> pages) {
        return pages.stream().map(SitemapPage::path).toList();
    }

    @BeforeEach
    void noData() {
        when(factions.findAllActive()).thenReturn(List.of(faction(FACTION, null)));
        when(operatives.search(any(), any(), any())).thenReturn(page(List.of()));
        when(missions.search(any(), any(), anyBoolean(), any())).thenReturn(page(List.of()));
        when(decisionPoints.search(any(), anyBoolean(), any(), any())).thenReturn(page(List.of()));
    }

    private void operativesOf(final String faction, final Operative... found) {
        when(operatives.search(eq(faction), eq(new OperativeFilter(null, null, null, false)), any()))
                .thenReturn(page(List.of(found)));
    }

    private void profiles(final UserProfile... found) {
        when(profiles.findAllById(anyCollection())).thenAnswer(invocation -> {
            Collection<UUID> ids = invocation.getArgument(0);
            return List.of(found).stream().filter(profile -> ids.contains(profile.getId())).toList();
        });
    }

    @Test
    void theListsAndTheFactionsAreAlwaysThereButNoPersonalPage() {
        List<SitemapPage> pages = service.publicPages();

        assertThat(paths(pages)).containsExactly("/", "/operative", "/factions", "/missions", "/history",
                "/history/timeline", "/factions/" + FACTION);
        assertThat(pages.getLast().lastModified()).isEqualTo(MODIFIED);
        assertThat(paths(pages)).noneMatch(path -> path.startsWith("/user-profile") || path.startsWith("/briefings")
                || path.startsWith("/debriefs") || path.startsWith("/reports") || path.startsWith("/arbitration"));
        verify(profiles, never()).findAllById(anyCollection());
    }

    @Test
    void anActiveOperativeOfAnActiveOwnerIsListedWithItsLastChange() {
        Operative listed = operative(FACTION, active.getId());
        operativesOf(FACTION, listed);
        profiles(active);

        List<SitemapPage> pages = service.publicPages();

        assertThat(pages).contains(new SitemapPage("/operative/" + listed.getId(), MODIFIED));
    }

    @Test
    void anOperativeWithoutOwnerIsListed() {
        Operative organisation = operative(FACTION, null);
        operativesOf(FACTION, organisation);

        assertThat(paths(service.publicPages())).contains("/operative/" + organisation.getId());
        verify(profiles, never()).findAllById(anyCollection());
    }

    @Test
    void aRetiredOperativeIsNotListed() {
        Operative retired = operative(FACTION, null).toBuilder().deleted(MODIFIED).build();
        operativesOf(FACTION, retired);

        assertThat(paths(service.publicPages())).doesNotContain("/operative/" + retired.getId());
    }

    @Test
    void aFrozenOperativeIsNotListed() {
        Operative frozen = operative(FACTION, null).pseudonymize(Clock.fixed(NOW, ZoneOffset.UTC));
        operativesOf(FACTION, frozen);

        assertThat(frozen.isFrozen()).isTrue();
        assertThat(paths(service.publicPages())).doesNotContain("/operative/" + frozen.getId());
    }

    @Test
    void aPseudonymisedActiveOperativeIsNotListed() {
        Operative pseudonymised = operative(FACTION, null).pseudonymize(Clock.fixed(NOW, ZoneOffset.UTC))
                .reactivate(Clock.fixed(NOW, ZoneOffset.UTC));
        operativesOf(FACTION, pseudonymised);

        assertThat(pseudonymised.isRetired()).isFalse();
        assertThat(paths(service.publicPages())).doesNotContain("/operative/" + pseudonymised.getId());
    }

    @Test
    void anOperativeOfALockedOwnerIsNotListed() {
        Operative ofLocked = operative(FACTION, locked.getId());
        operativesOf(FACTION, ofLocked);
        profiles(locked);

        assertThat(paths(service.publicPages())).doesNotContain("/operative/" + ofLocked.getId());
    }

    @Test
    void anOperativeOfAClosedOwnerIsNotListed() {
        Operative ofClosed = operative(FACTION, closed.getId());
        operativesOf(FACTION, ofClosed);
        profiles(closed);

        assertThat(paths(service.publicPages())).doesNotContain("/operative/" + ofClosed.getId());
    }

    @Test
    void anOperativeOfAnUnknownOwnerIsNotListed() {
        Operative ofUnknown = operative(FACTION, UUID.randomUUID());
        operativesOf(FACTION, ofUnknown);
        profiles();

        assertThat(paths(service.publicPages())).doesNotContain("/operative/" + ofUnknown.getId());
    }

    @Test
    void anOperativeOfADeletedOrUnknownFactionIsNotListed() {
        when(factions.findAllActive()).thenReturn(List.of(faction(FACTION, null), faction(OTHER, MODIFIED)));
        Operative ofDeleted = operative(OTHER, null);
        Operative strayed = operative(OTHER, null);
        operativesOf(OTHER, ofDeleted);
        operativesOf(FACTION, strayed);

        List<String> paths = paths(service.publicPages());

        assertThat(paths).doesNotContain("/operative/" + ofDeleted.getId(), "/operative/" + strayed.getId(),
                "/factions/" + OTHER);
        verify(operatives, never()).search(eq(OTHER), any(), any());
    }

    @Test
    void onlyPublishedMissionsAreListedOnceEach() {
        when(factions.findAllActive()).thenReturn(List.of(faction(FACTION, null), faction(OTHER, null)));
        Mission published = Mission.builder().id(UUID.randomUUID()).name("Published").published(true)
                .modified(MODIFIED).build();
        Mission draft = Mission.builder().id(UUID.randomUUID()).name("Draft").published(false).build();
        Mission deleted = Mission.builder().id(UUID.randomUUID()).name("Deleted").published(true)
                .deleted(MODIFIED).build();
        when(missions.search(any(), eq(MissionFilter.all()), eq(true), any()))
                .thenReturn(page(List.of(published, draft, deleted)));

        List<SitemapPage> pages = service.publicPages();

        assertThat(pages).containsOnlyOnce(new SitemapPage("/missions/" + published.getId(), MODIFIED));
        assertThat(paths(pages)).doesNotContain("/missions/" + draft.getId(), "/missions/" + deleted.getId());
    }

    @Test
    void onlyRatedDecisionPointsAreListed() {
        DecisionPoint rated = DecisionPoint.builder().id(UUID.randomUUID()).name("Rated").rated(MODIFIED)
                .modified(MODIFIED).build();
        DecisionPoint open = DecisionPoint.builder().id(UUID.randomUUID()).name("Open").build();
        when(decisionPoints.search(eq(new DecisionPointFilter(null, null, DecisionPointState.RATED, false)), eq(true),
                eq(OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC)), any())).thenReturn(page(List.of(rated, open)));

        List<String> paths = paths(service.publicPages());

        assertThat(paths).contains("/history/" + rated.getId()).doesNotContain("/history/" + open.getId());
    }

    @Test
    void everyPageOfTheDatabaseIsRead() {
        List<Operative> first = IntStream.range(0, SitemapService.PAGE_SIZE).mapToObj(i -> operative(FACTION, null))
                .toList();
        Operative last = operative(FACTION, null);
        List<PageRequest> requests = new ArrayList<>();
        when(operatives.search(eq(FACTION), any(), any())).thenAnswer(invocation -> {
            PageRequest request = invocation.getArgument(2);
            requests.add(request);
            List<Operative> content = request.page() == 0 ? first : List.of(last);
            return new Page<>(content, request.page(), SitemapService.PAGE_SIZE, SitemapService.PAGE_SIZE + 1L);
        });

        assertThat(paths(service.publicPages())).contains("/operative/" + last.getId())
                .hasSize(7 + SitemapService.PAGE_SIZE + 1);
        assertThat(requests).extracting(PageRequest::page).containsExactly(0, 1);
    }
}
