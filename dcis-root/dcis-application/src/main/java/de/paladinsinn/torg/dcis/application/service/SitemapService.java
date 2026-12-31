/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointVisibility;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.application.port.in.SitemapQuery;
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
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The public pages of the DCIS for the sitemap (ADR-069), as an anonymous visitor sees them. The service has no port
 * of the caller and decides with {@link OperativeCaller#anonymous()}.
 *
 * <p>An operative appears in the sitemap only if its faction exists and is not deleted, it is active (not retired,
 * which includes a deleted and a frozen one), it is not pseudonymised, and its owner, if it has one, has an active user
 * profile: neither locked nor closed. An operative without an owner belongs to the organisation and appears. The page
 * of every other operative stays readable, but no search engine learns of it from the sitemap (ADR-041).</p>
 */
@Slf4j
@RequiredArgsConstructor
public class SitemapService implements SitemapQuery {
    /** The size of one page of the database reads. */
    static final int PAGE_SIZE = 500;

    private static final OperativeCaller ANONYMOUS = OperativeCaller.anonymous();
    private static final List<String> LISTS = List.of("/", "/operative", "/factions", "/missions", "/history",
            "/history/timeline");

    @NonNull
    private final FactionPersistencePort factions;
    @NonNull
    private final OperativePersistencePort operatives;
    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final MissionPersistencePort missions;
    @NonNull
    private final DecisionPointPersistencePort decisionPoints;
    @NonNull
    private final Clock clock;

    @Override
    public List<SitemapPage> publicPages() {
        List<SitemapPage> pages = new ArrayList<>();
        LISTS.forEach(path -> pages.add(SitemapPage.of(path)));
        List<Faction> active = factions.findAllActive().stream().filter(faction -> !faction.isDeleted()).toList();
        active.forEach(faction -> pages.add(new SitemapPage("/factions/" + faction.getSlug(), faction.getModified())));
        Set<String> slugs = active.stream().map(Faction::getSlug).collect(Collectors.toSet());
        operativesOf(slugs).forEach(operative ->
                pages.add(new SitemapPage("/operative/" + operative.getId(), operative.getModified())));
        missionsOf(slugs).forEach(mission ->
                pages.add(new SitemapPage("/missions/" + mission.getId(), mission.getModified())));
        ratedDecisionPoints().forEach(point ->
                pages.add(new SitemapPage("/history/" + point.getId(), point.getModified())));
        log.debug("Listed the public pages of the sitemap. pages={}", pages.size());
        return List.copyOf(pages);
    }

    private List<Operative> operativesOf(final Set<String> slugs) {
        OperativeFilter active = new OperativeFilter(null, null, null, false);
        List<Operative> candidates = new ArrayList<>();
        for (String slug : slugs) {
            all(request -> operatives.search(slug, active, request)).stream()
                    .filter(operative -> slugs.contains(operative.getFaction()))
                    .filter(operative -> !operative.isRetired() && !operative.isPseudonymized())
                    .forEach(candidates::add);
        }
        Set<UUID> owners = candidates.stream().map(Operative::getOwner).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, UserProfile> byId = new HashMap<>();
        if (!owners.isEmpty()) {
            profiles.findAllById(owners).forEach(profile -> byId.putIfAbsent(profile.getId(), profile));
        }
        return candidates.stream().filter(operative -> hasActiveOwnerOrNone(operative, byId)).toList();
    }

    private static boolean hasActiveOwnerOrNone(final Operative operative, final Map<UUID, UserProfile> profiles) {
        if (operative.getOwner() == null) {
            return true;
        }
        UserProfile owner = profiles.get(operative.getOwner());
        return owner != null && owner.isActive();
    }

    private List<Mission> missionsOf(final Set<String> slugs) {
        Map<UUID, Mission> byId = new LinkedHashMap<>();
        for (String slug : slugs) {
            all(request -> missions.search(slug, MissionFilter.all(), true, request)).stream()
                    .filter(mission -> !mission.isDeleted() && MissionVisibility.canRead(mission, ANONYMOUS))
                    .forEach(mission -> byId.putIfAbsent(mission.getId(), mission));
        }
        return List.copyOf(byId.values());
    }

    private List<DecisionPoint> ratedDecisionPoints() {
        DecisionPointFilter rated = new DecisionPointFilter(null, null, DecisionPointState.RATED, false);
        OffsetDateTime now = OffsetDateTime.now(clock);
        return all(request -> decisionPoints.search(rated, true, now, request)).stream()
                .filter(point -> DecisionPointVisibility.canRead(point, ANONYMOUS))
                .toList();
    }

    private static <T> List<T> all(final Function<PageRequest, Page<T>> pages) {
        List<T> result = new ArrayList<>();
        int number = 0;
        Page<T> page;
        do {
            page = pages.apply(new PageRequest(number++, PAGE_SIZE));
            result.addAll(page.content());
        } while (!page.content().isEmpty() && number < page.totalPages());
        return result;
    }
}
